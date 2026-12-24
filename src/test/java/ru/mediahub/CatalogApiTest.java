package ru.mediahub;

import com.fasterxml.jackson.databind.JsonNode;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static ru.mediahub.ApiAssertions.problem;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
@Import({MongoTestConfiguration.class, RedisTestConfiguration.class})
class CatalogApiTest {
    private static final String VIDEOS = "/api/videos";
    private static final String PODCASTS = "/api/podcasts";
    private static final String AUDIO = "https://example.org/audio.mp3";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @LocalServerPort
    int port;

    private RequestSpecification request() {
        return given().port(port).contentType("application/json");
    }

    @Test
    void exposesSwaggerUiAndOpenApiContracts() {
        request().get("/swagger-ui/index.html").then().statusCode(200).contentType("text/html");

        var doc = request().get("/v3/api-docs").then().statusCode(200).extract().as(JsonNode.class);
        var paths = doc.path("paths");
        assertThat(paths.findValues("operationId")).hasSize(24);
        paths.properties().forEach(path -> path.getValue().properties().forEach(operation -> {
            String method = operation.getKey();
            var responses = operation.getValue().path("responses");
            if (method.equals("delete")) {
                assertThat(responses.has("204")).isTrue();
            } else {
                String status = method.equals("post") ? "201" : "200";
                assertThat(responses.path(status).path("content").has("application/json"))
                        .as("%s %s", method, path.getKey()).isTrue();
            }
            if (!path.getKey().equals("/api/rankings/views")) {
                assertProblemResponse(responses.path("400"));
            }
            if (path.getKey().contains("{id}")) {
                assertProblemResponse(responses.path("404"));
            }
        }));
        assertThat(doc.at("/components/schemas/ProblemDetail/properties/errors/type").asText()).isEqualTo("array");
    }

    private static void assertProblemResponse(JsonNode response) {
        assertThat(response.path("content").path("application/problem+json").path("schema").path("$ref").asText())
                .isEqualTo("#/components/schemas/ProblemDetail");
    }

    @Test
    void createsReadsReplacesAndDeletesVideo() {
        var video = Map.of("title", "Видео", "url", "https://example.org/video.mp4", "durationSeconds", 90);
        int id = create(VIDEOS, video);
        String path = VIDEOS + "/" + id;
        var original = withId(id, video);
        request().get(VIDEOS).then().statusCode(200)
                .body("content", contains(original), "page.totalElements", equalTo(1));

        invalidField(request().body(Map.of("title", "Видео", "url", "/video", "durationSeconds", 90))
                .post(VIDEOS), VIDEOS, "url");
        invalidField(request().body(Map.of("title", "Новое", "url", video.get("url"), "durationSeconds", 0))
                .put(path), path, "durationSeconds");
        request().get(path).then().statusCode(200).body("$", equalTo(original));

        var update = Map.of("title", "Новое", "url", "https://example.org/new.mp4", "durationSeconds", 60);
        var expected = withId(id, update);
        request().body(update).put(path).then().statusCode(200).body("$", equalTo(expected));
        request().get(path).then().statusCode(200).body("$", equalTo(expected));
        deleteMaterial(VIDEOS, id, video);
    }

    @Test
    void createsReadsReplacesAndDeletesPodcastWithEpisodes() {
        var first = episode(1, "Первый");
        var second = episode(2, "Второй");
        var podcast = Map.of("title", "Подкаст", "episodes", List.of(first, second));
        int id = create(PODCASTS, podcast);
        String path = PODCASTS + "/" + id;
        request().get(PODCASTS).then().statusCode(200)
                .body("content", hasItem(Map.of("id", id, "title", "Подкаст")), "page.number", equalTo(0));

        var invalid = new HashMap<>(first);
        invalid.put("durationSeconds", -1);
        invalidField(request().body(Map.of("title", "Новый", "episodes", List.of(invalid))).put(path),
                path, "episodes[0].durationSeconds");
        invalidField(request().body(Map.of("title", "Новый", "episodes", List.of(first, first))).put(path),
                path, "episodes");
        request().get(path).then().statusCode(200).body("$", equalTo(withId(id, podcast)));

        var updated = episode(2, "Обновлённый");
        var third = episode(3, "Третий");
        request().body(Map.of("title", "Новый", "episodes", List.of(third, updated))).put(path).then()
                .statusCode(200).body("id", equalTo(id), "title", equalTo("Новый"));
        request().get(path).then().statusCode(200)
                .body("id", equalTo(id), "title", equalTo("Новый"), "episodes", contains(updated, third));
        deleteMaterial(PODCASTS, id, podcast);
    }

    @Test
    void managesIndividualEpisodesWithoutChangingTheirNeighbours() {
        int id = create(PODCASTS, Map.of("title", "Подкаст", "episodes", List.of()));
        String podcast = PODCASTS + "/" + id;
        String episodes = podcast + "/episodes";
        String path = episodes + "/1";
        var first = episode(1, "Первый");
        var second = episode(2, "Второй");
        request().get(episodes).then().statusCode(200).body("$", empty());
        problem(request().get(episodes + "/0"), 400, episodes + "/0").body("$", not(hasKey("errors")));
        request().body(second).post(episodes).then().statusCode(201);
        request().body(first).post(episodes).then().statusCode(201)
                .header("Location", endsWith(path)).body("$", equalTo(first));
        request().get(path).then().statusCode(200).body("$", equalTo(first));

        invalidField(request().body(episode(1, "Дубликат")).post(episodes), episodes, "number");
        invalidField(request().body(episode(0, "Ноль")).post(episodes), episodes, "number");
        request().get(episodes).then().statusCode(200).body("$", contains(first, second));

        var update = Map.of("title", "Новый", "audioUrl", "https://example.org/new.mp3", "durationSeconds", 30);
        var updated = new HashMap<String, Object>(update);
        updated.put("number", 1);
        request().body(update).put(path).then().statusCode(200).body("$", equalTo(updated));
        request().get(podcast).then().statusCode(200).body("episodes", contains(updated, second));
        request().delete(path).then().statusCode(204).body(emptyString());
        assertMissing(path, update);
        request().get(episodes).then().statusCode(200).body("$", contains(second));

        request().delete(podcast).then().statusCode(204);
        problem(request().get(episodes), 404, episodes).body("$", not(hasKey("errors")));
        problem(request().body(first).post(episodes), 404, episodes).body("$", not(hasKey("errors")));
        assertMissing(episodes + "/2", update);
    }

    @Test
    void reportsInvalidAudioUrlWithoutChangingEpisode() {
        var first = episode(1, "Первый");
        int id = create(PODCASTS, Map.of("title", "Подкаст", "episodes", List.of(first)));
        String podcast = PODCASTS + "/" + id;
        String path = podcast + "/episodes/1";
        Response response = request().body(Map.of("title", "Новый", "audioUrl", "/audio", "durationSeconds", 10))
                .put(path);
        request().get(path).then().statusCode(200).body("$", equalTo(first));
        request().delete(podcast).then().statusCode(204);
        invalidField(response, path, "audioUrl");
    }

    private static Map<String, Object> episode(int number, String title) {
        return Map.of("number", number, "title", title, "audioUrl", AUDIO, "durationSeconds", 60);
    }

    private static Map<String, Object> withId(int id, Map<String, ?> body) {
        var expected = new HashMap<String, Object>(body);
        expected.put("id", id);
        return expected;
    }

    private int create(String base, Map<String, ?> body) {
        Response response = request().body(body).post(base);
        int id = response.then().statusCode(201).extract().path("id");
        response.then().header("Location", endsWith(base + "/" + id)).body("$", equalTo(withId(id, body)));
        return id;
    }

    private void deleteMaterial(String base, int id, Map<String, ?> body) {
        String path = base + "/" + id;
        request().delete(path).then().statusCode(204).body(emptyString());
        request().get(base).then().statusCode(200).body("content.id", not(hasItem(id)));
        assertMissing(path, body);
    }

    private void assertMissing(String path, Map<String, ?> body) {
        problem(request().get(path), 404, path).body("$", not(hasKey("errors")));
        problem(request().body(body).put(path), 404, path).body("$", not(hasKey("errors")));
        problem(request().delete(path), 404, path).body("$", not(hasKey("errors")));
    }

    private void invalidField(Response response, String path, String field) {
        problem(response, 400, path)
                .body("errors.field", contains(field), "errors[0].message", not(blankOrNullString()));
    }
}
