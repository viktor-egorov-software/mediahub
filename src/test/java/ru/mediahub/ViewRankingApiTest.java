package ru.mediahub;

import io.restassured.specification.RequestSpecification;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ru.mediahub.podcast.PodcastService;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.when;
import static ru.mediahub.ApiAssertions.problem;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
@Import({MongoTestConfiguration.class, RedisTestConfiguration.class})
class ViewRankingApiTest {
    private static final String CACHE = "ranking:views";
    private static final String RANKING = "/api/rankings/views";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    StringRedisTemplate redis;

    @MockitoBean
    Clock clock;

    @LocalServerPort
    int port;

    @BeforeEach
    void clearRankingCache() {
        redis.delete(CACHE);
    }

    private RequestSpecification request() {
        return given().port(port).contentType("application/json");
    }

    private int create(String type, Map<String, ?> body) {
        return request().body(body).post("/api/" + type).then().statusCode(201).extract().path("id");
    }

    @Test
    void servesFullResponsesFromRedisWithoutSqlAndCountsBothViews(@Autowired EntityManagerFactory factory) {
        when(clock.instant()).thenReturn(Instant.parse("2026-04-01T12:00:00Z"));
        var first = Map.of("number", 1, "title", "First", "audioUrl", "https://example.org/1", "durationSeconds", 10);
        var second = Map.of("number", 2, "title", "Second", "audioUrl", "https://example.org/2", "durationSeconds", 20);
        int podcast = create("podcasts", Map.of("title", "Podcast", "episodes", List.of(second, first)));
        int article = create("articles", Map.of("title", "Article", "text", "Text", "author", "Author",
                "publicationDate", "2026-01-01"));
        int video = create("videos", Map.of("title", "Video", "url", "https://example.org/v", "durationSeconds", 10));

        var stats = factory.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
        try {
            for (var entry : Map.of("articles", article, "videos", video, "podcasts", podcast).entrySet()) {
                String path = "/api/" + entry.getKey() + "/" + entry.getValue();
                String key = entry.getKey() + "::" + entry.getValue();
                var original = request().get(path).then().statusCode(200).extract().asString();
                assertThat(redis.getExpire(key)).isBetween(1L, 300L);
                assertThat(redis.opsForValue().get(key)).isEqualTo(original);
                long statements = stats.getPrepareStatementCount();
                request().get(path).then().statusCode(200).body(equalTo(original));
                assertThat(stats.getPrepareStatementCount()).isEqualTo(statements);
            }
        } finally {
            stats.setStatisticsEnabled(false);
        }
        request().get(RANKING).then().statusCode(200).body("$", containsInAnyOrder(
                Map.of("type", "articles", "id", article, "views", 2),
                Map.of("type", "videos", "id", video, "views", 2),
                Map.of("type", "podcasts", "id", podcast, "views", 2)));
    }

    @Test
    void showsUpdatedPodcastAndRemovesDeletedPodcastFromRanking() {
        when(clock.instant()).thenReturn(Instant.parse("2026-05-01T12:00:00Z"));
        int id = create("podcasts", Map.of("title", "Подкаст", "episodes", List.of()));
        String path = "/api/podcasts/" + id;
        request().get(path).then().statusCode(200).body("title", equalTo("Подкаст"));
        request().get(path).then().statusCode(200).body("title", equalTo("Подкаст"));
        request().get(RANKING).then().statusCode(200)
                .body("$", contains(Map.of("type", "podcasts", "id", id, "views", 2)));

        var episode = Map.of("number", 1, "title", "Выпуск", "audioUrl", "https://example.org/1", "durationSeconds", 10);
        var update = Map.of("title", "Новый подкаст", "episodes", List.of(episode));
        var expected = Map.of("id", id, "title", "Новый подкаст", "episodes", List.of(episode));
        request().body(update).put(path).then().statusCode(200).body("$", equalTo(expected));
        request().get(path).then().statusCode(200).body("$", equalTo(expected));

        request().delete(path).then().statusCode(204);
        problem(request().get(path), 404, path);
        request().get(RANKING).then().statusCode(200).body("$", empty());
    }

    @Test
    void countsOnlySuccessfulDetailReadsAcrossTheHourBoundary() {
        when(clock.instant()).thenReturn(Instant.parse("2026-01-01T12:59:40Z"));
        int id = create("videos", Map.of("title", "Video", "url", "https://example.org/v", "durationSeconds", 10));
        String path = "/api/videos/" + id;
        request().get(path).then().statusCode(200);

        when(clock.instant()).thenReturn(Instant.parse("2026-01-01T13:00:00Z"));
        request().get("/api/videos").then().statusCode(200);
        request().get("/api/videos/999999").then().statusCode(404);
        request().get(RANKING).then().statusCode(200).body("$", contains(Map.of("type", "videos", "id", id, "views", 1)));
        request().get(path).then().statusCode(200);
        request().get(RANKING).then().body("views", contains(1));

        assertThat(redis.getExpire(CACHE)).isBetween(1L, 30L);
        redis.expire(CACHE, Duration.ZERO);
        request().get(RANKING).then().body("views", contains(2));

        when(clock.instant()).thenReturn(Instant.parse("2026-01-01T13:59:59Z"));
        redis.expire(CACHE, Duration.ZERO);
        request().get(RANKING).then().body("views", contains(1));
        when(clock.instant()).thenReturn(Instant.parse("2026-01-01T14:00:00Z"));
        request().get(RANKING).then().body("views", contains(1));
        redis.expire(CACHE, Duration.ZERO);
        request().get(RANKING).then().body("$", empty());
    }

    @Test
    void retainsViewsOnRollback(@Autowired TransactionTemplate transaction, @Autowired PodcastService podcasts) {
        when(clock.instant()).thenReturn(Instant.parse("2026-03-01T12:00:00Z"));
        int id = create("podcasts", Map.of("title", "Podcast", "episodes", List.of()));
        request().get("/api/podcasts/" + id).then().statusCode(200);

        transaction.executeWithoutResult(status -> {
            podcasts.delete(id);
            status.setRollbackOnly();
        });

        assertThat(redis.hasKey("podcasts::" + id)).isTrue();
        request().get(RANKING).then().body("$", contains(Map.of("type", "podcasts", "id", id, "views", 1)));
    }

    @Test
    void keepsTypesSeparateAndRefillsTopTenAfterDeletion() {
        when(clock.instant()).thenReturn(Instant.parse("2026-02-01T12:00:00Z"));
        int podcast = create("podcasts", Map.of("title", "Podcast", "episodes", List.of()));
        String leader = "/api/podcasts/" + podcast;
        for (int i = 0; i < 3; i++) {
            request().get(leader).then().statusCode(200);
        }
        when(clock.instant()).thenReturn(Instant.parse("2026-02-01T12:59:00Z"));
        for (int i = 0; i < 10; i++) {
            int id = create("articles", Map.of("title", "Article", "text", "Text", "author", "Author",
                    "publicationDate", "2026-01-01"));
            request().get("/api/articles/" + id).then().statusCode(200);
        }
        request().get(RANKING).then().statusCode(200).body("$", hasSize(10),
                "[0]", equalTo(Map.of("type", "podcasts", "id", podcast, "views", 3)));
        request().delete(leader).then().statusCode(204);
        long minute = clock.instant().getEpochSecond() / 60;
        String member = "PODCASTS:" + podcast;
        assertThat(redis.opsForZSet().score("views:" + (minute - 59), member)).isNull();
        assertThat(redis.opsForZSet().score(CACHE, member)).isNull();
        request().get(RANKING).then().statusCode(200).body("$", hasSize(10),
                "type", everyItem(equalTo("articles")), "id", hasItem(podcast), "views", everyItem(equalTo(1)));
    }
}
