package ru.mediahub;

import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
@Import({MongoTestConfiguration.class, RedisTestConfiguration.class})
class ViewRankingApiTest {
    private static final String RANKING = "/api/rankings/views";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @MockitoBean
    Clock clock;

    @LocalServerPort
    int port;

    private RequestSpecification request() {
        return given().port(port).contentType("application/json");
    }

    private int create(String type, Map<String, ?> body) {
        return request().body(body).post("/api/" + type).then().statusCode(201).extract().path("id");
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
        request().get(RANKING).then().body("views", contains(2));

        when(clock.instant()).thenReturn(Instant.parse("2026-01-01T13:59:00Z"));
        request().get(RANKING).then().body("views", contains(1));
        when(clock.instant()).thenReturn(Instant.parse("2026-01-01T14:00:00Z"));
        request().get(RANKING).then().body("$", empty());
    }

    @Test
    void keepsTypesSeparateAndRefillsTopTenAfterDeletion() {
        when(clock.instant()).thenReturn(Instant.parse("2026-02-01T12:00:00Z"));
        int podcast = create("podcasts", Map.of("title", "Podcast", "episodes", List.of()));
        String leader = "/api/podcasts/" + podcast;
        for (int i = 0; i < 3; i++) {
            request().get(leader).then().statusCode(200);
        }
        for (int i = 0; i < 10; i++) {
            int id = create("articles", Map.of("title", "Article", "text", "Text", "author", "Author",
                    "publicationDate", "2026-01-01"));
            request().get("/api/articles/" + id).then().statusCode(200);
        }
        request().get(RANKING).then().statusCode(200).body("$", hasSize(10),
                "[0]", equalTo(Map.of("type", "podcasts", "id", podcast, "views", 3)));
        request().delete(leader).then().statusCode(204);
        request().get(RANKING).then().statusCode(200).body("$", hasSize(10),
                "type", everyItem(equalTo("articles")), "id", hasItem(podcast), "views", everyItem(equalTo(1)));
    }
}
