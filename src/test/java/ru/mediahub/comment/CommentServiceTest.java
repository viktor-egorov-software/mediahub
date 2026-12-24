package ru.mediahub.comment;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import ru.mediahub.content.ContentLookup;
import ru.mediahub.content.ContentRef;
import ru.mediahub.content.ContentType;
import ru.mediahub.error.NotFoundException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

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
    private final PageRequest page = PageRequest.of(0, 2);

    @Test
    void rejectsMissingMaterialBeforeMongoAccess() {
        assertThatThrownBy(() -> comments.tree(content, page)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> comments.create(content, null, new CommentRequest("Ответ", null)))
                .isInstanceOf(NotFoundException.class);

        verifyNoInteractions(repository);
    }

    @Test
    void rejectsParentOutsideDiscussion() {
        when(catalog.exists(content)).thenReturn(true);

        assertThatThrownBy(() -> comments.create(content, "other", new CommentRequest("Ответ", null)))
                .isInstanceOf(NotFoundException.class);

        verify(repository).findByIdAndContent("other", content);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void rejectsLegacyReplyWithoutRoot() {
        when(catalog.exists(content)).thenReturn(true);
        var legacy = new Comment("old", content, "parent", null, "Ответ", null, Instant.EPOCH);
        when(repository.findByIdAndContent("old", content)).thenReturn(Optional.of(legacy));

        assertThatThrownBy(() -> comments.create(content, "old", new CommentRequest("Ответ", null)))
                .isInstanceOf(NotFoundException.class);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void skipsReplyQueryOnEmptyPageAndKeepsTotal() {
        when(catalog.exists(content)).thenReturn(true);
        when(repository.findByContentAndParentIdIsNullOrderByCreatedAtAscIdAsc(content, page.next()))
                .thenReturn(new PageImpl<>(List.of(), page.next(), 2));

        var empty = comments.tree(content, page.next());

        assertThat(empty).isEmpty();
        assertThat(empty.getTotalElements()).isEqualTo(2);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void fetchesRepliesForSelectedRootsTogetherAndPreservesOrder() {
        when(catalog.exists(content)).thenReturn(true);
        var first = new Comment("b", content, null, null, "Один", null, Instant.EPOCH);
        var second = new Comment("c", content, null, null, "Два", null, Instant.EPOCH);
        var leaf = new Comment("0", content, "a", "b", "Вложенный ответ", null, Instant.EPOCH);
        var child = new Comment("a", content, "b", "b", "Ответ", null, Instant.EPOCH);
        var sibling = new Comment("d", content, "b", "b", "Ещё ответ", null, Instant.EPOCH);
        when(repository.findByContentAndParentIdIsNullOrderByCreatedAtAscIdAsc(content, page))
                .thenReturn(new PageImpl<>(List.of(first, second), page, 3));
        when(repository.findByContentAndRootIdInOrderByCreatedAtAscIdAsc(content, List.of("b", "c")))
                .thenReturn(List.of(leaf, child, sibling));

        var tree = comments.tree(content, page);

        assertThat(tree.getTotalElements()).isEqualTo(3);
        assertThat(tree).extracting(CommentResponse::id).containsExactly("b", "c");
        var replies = tree.getContent().getFirst().replies();
        assertThat(replies).extracting(CommentResponse::id).containsExactly("a", "d");
        assertThat(replies.getFirst().replies()).extracting(CommentResponse::id).containsExactly("0");
        assertThat(tree.getContent().getLast().replies()).isEmpty();
        verify(repository).findByContentAndRootIdInOrderByCreatedAtAscIdAsc(content, List.of("b", "c"));
        verifyNoMoreInteractions(repository);
    }

    @Test
    void snapshotsReplies() {
        var replies = new ArrayList<CommentResponse>();
        var result = new CommentResponse("a", "Текст", null, Instant.EPOCH, replies);

        replies.add(result);

        assertThat(result.replies()).isEmpty();
        assertThatThrownBy(result.replies()::clear).isInstanceOf(UnsupportedOperationException.class);
    }
}
