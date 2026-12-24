package ru.mediahub.comment;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.mediahub.content.ContentRef;
import ru.mediahub.content.ContentType;

import java.util.Locale;

@RestController
@RequestMapping("/api/{type:articles|videos|podcasts}/{id}/comments")
class CommentController {
    private final CommentService comments;

    CommentController(CommentService comments) {
        this.comments = comments;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    CommentResponse create(@PathVariable String type, @PathVariable long id,
                           @Valid @RequestBody CommentRequest request) {
        return comments.create(content(type, id), null, request);
    }

    @PostMapping("/{commentId}/replies")
    @ResponseStatus(HttpStatus.CREATED)
    CommentResponse reply(@PathVariable String type, @PathVariable long id, @PathVariable String commentId,
                          @Valid @RequestBody CommentRequest request) {
        return comments.create(content(type, id), commentId, request);
    }

    @GetMapping
    Page<CommentResponse> tree(@PathVariable String type, @PathVariable long id, Pageable pageable) {
        Sort sort = pageable.getSort();
        if (sort.isSorted() && !sort.equals(Sort.by("createdAt")) && !sort.equals(Sort.by("createdAt", "id"))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Комментарии упорядочены по возрастанию createdAt и id");
        }
        return comments.tree(content(type, id), pageable);
    }

    private static ContentRef content(String type, long id) {
        return new ContentRef(ContentType.valueOf(type.toUpperCase(Locale.ROOT)), id);
    }
}
