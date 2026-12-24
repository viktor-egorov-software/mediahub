package ru.mediahub.article;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.SortDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.mediahub.content.ContentRef;
import ru.mediahub.content.ContentType;
import ru.mediahub.error.ApiProblem;
import ru.mediahub.ranking.ViewRanking;

import java.net.URI;
import java.util.Set;

@Tag(name = "Статьи")
@ApiProblem.BadRequest
@RestController
@RequestMapping("/api/articles")
class ArticleController {
    private static final Set<String> SORT_FIELDS = Set.of("id", "title", "author", "publicationDate");
    private final ArticleService articles;
    private final ViewRanking ranking;

    ArticleController(ArticleService articles, ViewRanking ranking) {
        this.ranking = ranking;
        this.articles = articles;
    }

    @Operation(summary = "Создать статью")
    @ApiResponse(responseCode = "201", description = "Ресурс создан", useReturnTypeSchema = true,
            headers = @Header(name = "Location", description = "Путь к созданному ресурсу", schema = @Schema(type = "string")))
    @PostMapping
    ResponseEntity<ArticleResponse> create(@Valid @RequestBody ArticleRequest request) {
        ArticleResponse article = articles.create(request);
        return ResponseEntity.created(URI.create("/api/articles/" + article.id())).body(article);
    }

    @Operation(summary = "Страница статей",
            description = "Сортировка по id, title, author или publicationDate. По умолчанию сначала новые по publicationDate, затем по убыванию id.")
    @ApiResponse(responseCode = "200", description = "Успешный ответ", useReturnTypeSchema = true)
    @GetMapping
    Page<ArticleSummary> list(@SortDefault(sort = "publicationDate", direction = Sort.Direction.DESC) @ParameterObject Pageable pageable) {
        Sort sort = pageable.getSort();
        for (Sort.Order order : sort) {
            if (!SORT_FIELDS.contains(order.getProperty())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Сортировка доступна по id, title, author и publicationDate");
            }
        }
        if (sort.getOrderFor("id") == null) {
            sort = sort.and(Sort.by(Sort.Order.desc("id")));
        }
        return articles.list(PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort));
    }

    @Operation(summary = "Получить статью")
    @ApiProblem.NotFound
    @ApiResponse(responseCode = "200", description = "Успешный ответ", useReturnTypeSchema = true)
    @GetMapping("/{id}")
    ArticleResponse get(@PathVariable("id") long id) {
        ArticleResponse response = articles.get(id);
        ranking.recordView(new ContentRef(ContentType.ARTICLES, id));
        return response;
    }

    @Operation(summary = "Заменить статью")
    @ApiProblem.NotFound
    @ApiResponse(responseCode = "200", description = "Успешный ответ", useReturnTypeSchema = true)
    @PutMapping("/{id}")
    ArticleResponse replace(@PathVariable("id") long id, @Valid @RequestBody ArticleRequest request) {
        return articles.replace(id, request);
    }

    @Operation(summary = "Удалить статью")
    @ApiProblem.NotFound
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable("id") long id) {
        articles.delete(id);
    }
}
