package ru.mediahub.comment;

import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ru.mediahub.MongoTestConfiguration;
import ru.mediahub.RedisTestConfiguration;

import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static ru.mediahub.ApiAssertions.problem;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
@Import({MongoTestConfiguration.class, RedisTestConfiguration.class})
class CommentApiTest {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @LocalServerPort
    int port;

    @Test
    void pagesWholeThreadsAndCountsOnlyRoots() {
        int id = request().body(Map.of("title", "Подкаст", "episodes", List.of()))
                .post("/api/podcasts").then().statusCode(201).extract().path("id");
        String podcast = "/api/podcasts/" + id;
        String path = podcast + "/comments";
        String first = post(path, "Первая ветка");
        String second = post(path, "Вторая ветка");
        String reply = post(path + "/" + first + "/replies", "Ответ");
        var metadata = Map.of("tags", List.of("аудио", "новости"));
        var body = Map.of("text", "Вложенный ответ", "metadata", metadata);
        String leaf = request().body(body).post(path + "/" + reply + "/replies").then()
                .statusCode(201).body("metadata", equalTo(metadata)).extract().path("id");

        request().get(path).then().statusCode(200)
                .body("page.number", equalTo(0), "page.size", equalTo(20),
                        "page.totalElements", equalTo(2), "content.id", contains(first, second));
        request().get(path + "?size=1").then().statusCode(200)
                .body("page.totalPages", equalTo(2), "content.id", contains(first),
                        "content[0].replies.id", contains(reply),
                        "content[0].replies[0].replies.id", contains(leaf),
                        "content[0].replies[0].replies[0].text", equalTo("Вложенный ответ"),
                        "content[0].replies[0].replies[0].metadata", equalTo(metadata),
                        "content[0].replies[0].replies[0].replies", empty());
        request().get(path + "?size=1&page=1").then().statusCode(200)
                .body("content.id", contains(second), "content[0].replies", empty());
        request().get(path + "?size=101&page=1").then().statusCode(200)
                .body("page.size", equalTo(100), "page.totalElements", equalTo(2), "content", empty());
        request().get(path + "?sort=text").then().statusCode(400).contentType("application/problem+json");

        request().delete(podcast).then().statusCode(204);
        problem(request().get(path), 404, path);
        problem(request().body(body).post(path), 404, path);
    }

    private String post(String path, String text) {
        return request().body(Map.of("text", text)).post(path).then().statusCode(201).extract().path("id");
    }

    private RequestSpecification request() {
        return given().port(port).contentType("application/json");
    }
}
