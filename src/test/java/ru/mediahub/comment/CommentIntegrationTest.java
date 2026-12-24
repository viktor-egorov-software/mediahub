package ru.mediahub.comment;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ru.mediahub.MongoTestConfiguration;
import ru.mediahub.RedisTestConfiguration;
import ru.mediahub.content.ContentRef;
import ru.mediahub.content.ContentType;
import ru.mediahub.error.NotFoundException;
import ru.mediahub.podcast.PodcastService;
import ru.mediahub.podcast.dto.PodcastRequest;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Testcontainers
@Import({MongoTestConfiguration.class, RedisTestConfiguration.class})
class CommentIntegrationTest {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    CommentService comments;
    @Autowired
    CommentRepository repository;
    @Autowired
    PodcastService podcasts;

    private final CommentRequest request = new CommentRequest("Ответ", null);
    private final PageRequest firstPage = PageRequest.of(0, 1);

    @Test
    void readsNestedRepliesAndMetadata() {
        var content = newPodcast();
        Map<String, Object> metadata = Map.of("tags", List.of("java", "spring"), "episode", Map.of("number", 3));
        var root = comments.create(content, null, new CommentRequest("Начало", metadata));
        var reply = comments.create(content, root.id(), request);
        var leaf = comments.create(content, reply.id(), request);

        var tree = comments.tree(content, firstPage).getContent();

        assertThat(tree).hasSize(1);
        assertThat(tree.getFirst().metadata()).isEqualTo(metadata);
        assertThat(tree.getFirst().replies()).hasSize(1);
        assertThat(tree.getFirst().replies().getFirst().replies()).containsExactly(leaf);
    }

    @Test
    void pagesOnlyRootsWithStableOrderingAndCompleteBranches() {
        var content = newPodcast();
        repository.insert(List.of(
                new Comment("b", content, null, null, "Второй", null, Instant.EPOCH),
                new Comment("a", content, null, null, "Первый", null, Instant.EPOCH),
                new Comment("e", content, "b", "b", "Ответ", null, Instant.EPOCH),
                new Comment("c", content, "a", "a", "Позже", null, Instant.EPOCH.plusSeconds(1)),
                new Comment("d", content, "a", "a", "Раньше", null, Instant.EPOCH)));

        var first = comments.tree(content, firstPage);
        var second = comments.tree(content, firstPage.next());

        assertThat(first.getTotalElements()).isEqualTo(2);
        assertThat(first.getTotalPages()).isEqualTo(2);
        assertThat(first).extracting(CommentResponse::id).containsExactly("a");
        assertThat(first.getContent().getFirst().replies()).extracting(CommentResponse::id).containsExactly("d", "c");
        assertThat(second).extracting(CommentResponse::id).containsExactly("b");
        assertThat(second.getContent().getFirst().replies()).extracting(CommentResponse::id).containsExactly("e");
    }

    @Test
    void rejectsAnotherTypesParentAndCleansOnlyDeletedDiscussion(@Autowired JdbcTemplate jdbc) {
        var podcast = newPodcast();
        jdbc.update("""
                insert into articles(id, title, text, author, publication_date)
                values (?, 'Title', 'Text', 'Author', current_date)
                """, podcast.id());
        var article = new ContentRef(ContentType.ARTICLES, podcast.id());
        var other = comments.create(article, null, request);
        var root = comments.create(podcast, null, request);
        var reply = comments.create(podcast, root.id(), request);

        assertThatThrownBy(() -> comments.create(podcast, other.id(), request))
                .isInstanceOf(NotFoundException.class);
        assertThat(comments.tree(podcast, firstPage).getTotalElements()).isEqualTo(1);
        assertThat(comments.tree(article, firstPage)).containsExactly(other);

        podcasts.delete(podcast.id());

        assertThat(repository.existsById(root.id())).isFalse();
        assertThat(repository.existsById(reply.id())).isFalse();
        assertThat(comments.tree(article, firstPage)).containsExactly(other);
        assertThatThrownBy(() -> comments.tree(podcast, firstPage)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> comments.create(podcast, null, request)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void retainsDiscussionOnRollback(@Autowired TransactionTemplate transaction) {
        var podcast = newPodcast();
        var root = comments.create(podcast, null, request);

        transaction.executeWithoutResult(status -> {
            podcasts.delete(podcast.id());
            status.setRollbackOnly();
        });

        assertThat(comments.tree(podcast, firstPage)).containsExactly(root);
    }

    private ContentRef newPodcast() {
        long id = podcasts.create(new PodcastRequest("Подкаст", List.of())).id();
        return new ContentRef(ContentType.PODCASTS, id);
    }
}
