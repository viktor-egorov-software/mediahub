package ru.mediahub.comment;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.mediahub.content.ContentLookup;
import ru.mediahub.content.ContentRef;
import ru.mediahub.content.ContentType;
import ru.mediahub.error.NotFoundException;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CommentServiceTest {
    @Mock
    CommentRepository repository;
    @Mock
    ContentLookup catalog;
    @InjectMocks
    CommentService comments;

    private final ContentRef content = new ContentRef(ContentType.VIDEOS, 7);

    @Test
    void rejectsMissingMaterialBeforeMongoAccess() {
        assertThatThrownBy(() -> comments.tree(content)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> comments.create(content, null, new CommentRequest("Ответ", null)))
                .isInstanceOf(NotFoundException.class);

        verifyNoInteractions(repository);
    }

    @Test
    void rejectsParentOutsideDiscussion() {
        when(catalog.exists(content)).thenReturn(true);

        assertThatThrownBy(() -> comments.create(content, "other", new CommentRequest("Ответ", null)))
                .isInstanceOf(NotFoundException.class);

        verify(repository).existsByIdAndContent("other", content);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void returnsEmptyDiscussion() {
        when(catalog.exists(content)).thenReturn(true);

        assertThat(comments.tree(content)).isEmpty();
    }

    @Test
    void linksRepliesEvenWhenParentComesLater() {
        when(catalog.exists(content)).thenReturn(true);
        var child = new Comment("a", content, "b", "Ответ", null, Instant.EPOCH);
        var first = new Comment("b", content, null, "Один", null, Instant.EPOCH);
        var second = new Comment("c", content, null, "Два", null, Instant.EPOCH);
        when(repository.findAllByContentOrderByCreatedAtAscIdAsc(content))
                .thenReturn(List.of(child, first, second));

        var tree = comments.tree(content);

        assertThat(tree).extracting(CommentResponse::id).containsExactly("b", "c");
        assertThat(tree.getFirst().replies()).containsExactly(CommentResponse.from(child));
        assertThat(tree.getLast().replies()).isEmpty();
    }
}
