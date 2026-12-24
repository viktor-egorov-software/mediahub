package ru.mediahub.podcast;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ru.mediahub.MongoTestConfiguration;
import ru.mediahub.RedisTestConfiguration;
import ru.mediahub.podcast.dto.EpisodeRequest;
import ru.mediahub.podcast.dto.EpisodeUpdateRequest;
import ru.mediahub.podcast.dto.PodcastRequest;
import ru.mediahub.podcast.dto.PodcastResponse;
import ru.mediahub.podcast.dto.PodcastResponse.EpisodeResponse;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Testcontainers
@Import({MongoTestConfiguration.class, RedisTestConfiguration.class})
class PodcastIntegrationTest {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    PodcastService podcasts;
    @Autowired
    JdbcTemplate jdbc;

    @Test
    void evictsPodcastOnlyAfterEpisodeChangesCommit(@Autowired TransactionTemplate transaction,
                                                     @Autowired StringRedisTemplate redis) {
        var original = createPodcast();
        long id = original.id();
        String key = "podcasts::" + id;
        assertThat(podcasts.get(id)).isEqualTo(original);

        transaction.executeWithoutResult(status -> {
            podcasts.addEpisode(id, new EpisodeRequest(3, "Third", "https://example.org/3", 30));
            assertThat(redis.hasKey(key)).isTrue();
        });
        assertThat(redis.hasKey(key)).isFalse();
        assertThat(podcasts.get(id).episodes()).endsWith(new EpisodeResponse(3, "Third", "https://example.org/3", 30));

        var edited = podcasts.replaceEpisode(id, 3, new EpisodeUpdateRequest("Edited", "https://example.org/edit", 40));
        assertThat(redis.hasKey(key)).isFalse();
        assertThat(podcasts.get(id).episodes()).endsWith(edited);

        podcasts.deleteEpisode(id, 3);
        assertThat(redis.hasKey(key)).isFalse();
        assertThat(podcasts.get(id)).isEqualTo(original);
    }

    @Test
    void replacesEpisodesAndRemovesOmittedRows() {
        long id = createPodcast().id();
        podcasts.replace(id, new PodcastRequest("Updated", List.of(
                new EpisodeRequest(3, "Third", "https://example.org/3", 30),
                new EpisodeRequest(2, "Edited", "https://example.org/edit", 25))));

        assertThat(podcasts.get(id)).isEqualTo(new PodcastResponse(id, "Updated", List.of(
                new EpisodeResponse(2, "Edited", "https://example.org/edit", 25),
                new EpisodeResponse(3, "Third", "https://example.org/3", 30))));
        assertThat(episodeNumbers(id)).containsExactly(2, 3);
    }

    @Test
    void rollsBackPodcastAndEpisodesWhenDatabaseRejectsDuration() {
        var original = createPodcast();
        var request = new PodcastRequest("Updated", List.of(
                new EpisodeRequest(2, "Invalid", "https://example.org/2", -1),
                new EpisodeRequest(3, "Third", "https://example.org/3", 30)));

        assertThatThrownBy(() -> podcasts.replace(original.id(), request))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasStackTraceContaining("episodes_duration_seconds_check");
        assertThat(podcasts.get(original.id())).isEqualTo(original);
    }

    @Test
    void duplicateNumbersLeavePodcastUnchanged() {
        var original = createPodcast();
        var episode = new EpisodeRequest(3, "Third", "https://example.org/3", 30);
        var request = new PodcastRequest("Updated", List.of(episode, episode));

        assertThatThrownBy(() -> podcasts.replace(original.id(), request))
                .isInstanceOf(DuplicateEpisodeNumberException.class);
        assertThat(podcasts.get(original.id())).isEqualTo(original);
    }

    @Test
    void deletesOnlySelectedEpisode() {
        var original = createPodcast();
        var other = createPodcast();
        podcasts.deleteEpisode(original.id(), 1);

        assertThat(episodeNumbers(original.id())).containsExactly(2);
        assertThat(podcasts.listEpisodes(original.id())).containsExactly(original.episodes().get(1));
        assertThat(podcasts.get(other.id())).isEqualTo(other);
    }

    @Test
    void deletesOnlyEpisodesOfDeletedPodcast() {
        long id = createPodcast().id();
        var other = createPodcast();
        podcasts.delete(id);

        assertThat(jdbc.queryForList("select id from podcasts where id = ?", id)).isEmpty();
        assertThat(episodeNumbers(id)).isEmpty();
        assertThat(podcasts.get(other.id())).isEqualTo(other);
    }

    private PodcastResponse createPodcast() {
        return podcasts.create(new PodcastRequest("Podcast", List.of(
                new EpisodeRequest(1, "First", "https://example.org/1", 10),
                new EpisodeRequest(2, "Second", "https://example.org/2", 20))));
    }

    private List<Integer> episodeNumbers(long id) {
        return jdbc.queryForList("select number from episodes where podcast_id = ? order by number", Integer.class, id);
    }
}
