package ru.mediahub.article;

import io.restassured.response.Response;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ru.mediahub.MongoTestConfiguration;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
@Import(MongoTestConfiguration.class)
class ArticleApiTest {
    private static final String BASE = "/api/articles";
    private static final String ARTICLE = """
            {"title":"Заголовок","text":"Текст","author":"Автор","publicationDate":"2024-02-29"}
            """;

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @LocalServerPort
    int port;

    private RequestSpecification request() {
        return given().port(port).contentType("application/json");
    }

    @Test
    void createsReadsReplacesAndDeletesArticle() {
        Response created = request().body(ARTICLE).post(BASE);
        int id = created.then().statusCode(201)
                .body("title", equalTo("Заголовок"), "text", equalTo("Текст"), "author", equalTo("Автор"),
                        "publicationDate", equalTo("2024-02-29"))
                .extract().path("id");
        String path = BASE + "/" + id;
        created.then().header("Location", endsWith(path));
        request().get(BASE).then().statusCode(200).body("content[0].id", equalTo(id),
                "content[0].title", equalTo("Заголовок"), "content[0].author", equalTo("Автор"),
                "content[0].publicationDate", equalTo("2024-02-29"), "content[0]", not(hasKey("text")));

        problem(request().body(ARTICLE.replace("Заголовок", " ")).put(path), 400, path)
                .body("errors.field", hasItem("title"));
        request().get(path).then().statusCode(200).body("title", equalTo("Заголовок"), "text", equalTo("Текст"));

        request().body(ARTICLE.replace("Заголовок", "Обновление")).put(path).then()
                .statusCode(200).body("id", equalTo(id), "title", equalTo("Обновление"));
        request().get(path).then().statusCode(200).body("title", equalTo("Обновление"));
        request().delete(path).then().statusCode(204).body(emptyString());
        request().get(BASE).then().statusCode(200).body("content", empty(), "page.totalElements", equalTo(0));

        problem(request().get(path), 404, path).body("$", not(hasKey("errors")));
        problem(request().body(ARTICLE).put(path), 404, path).body("$", not(hasKey("errors")));
        problem(request().delete(path), 404, path).body("$", not(hasKey("errors")));
    }

    @Test
    void pagesSummariesInStableOrder() {
        int first = create(ARTICLE.replace("Заголовок", "B"));
        int second = create(ARTICLE.replace("Заголовок", "A"));
        int older = create(ARTICLE.replace("\"2024-02-29\"", "[2023,1,1]"));

        request().get(BASE).then().statusCode(200)
                .body("page.number", equalTo(0), "page.size", equalTo(20),
                        "page.totalElements", equalTo(3), "page.totalPages", equalTo(1),
                        "content.id", contains(second, first, older));
        request().get(BASE + "?size=2&page=1").then().statusCode(200)
                .body("page.number", equalTo(1), "page.size", equalTo(2),
                        "page.totalElements", equalTo(3), "page.totalPages", equalTo(2),
                        "content.id", contains(older));
        request().get(BASE + "?size=101&sort=author,asc").then().statusCode(200)
                .body("page.size", equalTo(100), "content.id", contains(older, second, first));
        request().get(BASE + "?sort=publicationDate,desc&sort=id,asc").then().statusCode(200)
                .body("content.id", contains(first, second, older));
        request().get(BASE + "?sort=title,asc").then().statusCode(200)
                .body("content.id", containsInRelativeOrder(second, first));

        for (int id : new int[]{first, second, older}) {
            request().delete(BASE + "/" + id).then().statusCode(204);
        }
    }

    private int create(String body) {
        return request().body(body).post(BASE).then().statusCode(201).extract().path("id");
    }

    @ParameterizedTest
    @ValueSource(strings = {"text", "unknown", "author.name"})
    void rejectsUnsupportedSortFields(String field) {
        problem(request().queryParam("sort", field).get(BASE), 400, BASE);
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"\"", "\"   \"", "null"})
    void rejectsBlankOrNullTitle(String title) {
        problem(request().body(ARTICLE.replace("\"Заголовок\"", title)).post(BASE), 400, BASE)
                .body("errors.field", hasItem("title"), "errors[0].message", not(blankOrNullString()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"title", "text", "author", "publicationDate"})
    void requiresEachField(String field) {
        String body = ARTICLE.replace("\"" + field + "\"", "\"omitted\"");
        problem(request().body(body).post(BASE), 400, BASE)
                .body("errors.field", hasItem(field), "errors[0].message", not(blankOrNullString()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"2026-02-30\"", "\"2024-02-29T00:00:00\"", "null"})
    void rejectsInvalidDate(String date) {
        problem(request().body(ARTICLE.replace("\"2024-02-29\"", date)).post(BASE), 400, BASE)
                .body("errors.field", hasItem("publicationDate"));
        request().get(BASE).then().statusCode(200).body("content", empty());
    }

    @Test
    void rejectsMalformedJsonWithoutExposingParserMessages() {
        problem(request().body(ARTICLE + "}").post(BASE), 400, BASE);
        problem(request().body("{").post(BASE), 400, BASE)
                .body("detail", equalTo("Некорректный JSON запроса"), "$", not(hasKey("trace")));
        request().get(BASE).then().statusCode(200).body("content", empty());
    }

    private ValidatableResponse problem(Response response, int status, String path) {
        return response.then().statusCode(status).contentType("application/problem+json")
                .body("type", not(blankOrNullString()), "title", not(blankOrNullString()),
                        "status", equalTo(status), "detail", not(blankOrNullString()), "instance", equalTo(path));
    }
}
