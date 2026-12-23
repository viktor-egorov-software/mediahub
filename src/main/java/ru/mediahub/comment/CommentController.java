package ru.mediahub.comment;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.mediahub.content.ContentRef;
import ru.mediahub.content.ContentType;

import java.util.List;
import java.util.Locale;

@RestController
@RequestMapping("/api/{type:articles|videos|podcasts}/{id}/comments")
class CommentController {
    private final CommentService comments;

    CommentController(CommentService comments) {
        this.comments = comments;
    }

    @PostMapping({"", "/{commentId}/replies"})
    @ResponseStatus(HttpStatus.CREATED)
    CommentResponse create(@PathVariable String type, @PathVariable long id,
                           @PathVariable(required = false) String commentId,
                           @Valid @RequestBody CommentRequest request) {
        return comments.create(content(type, id), commentId, request);
    }

    @GetMapping
    List<CommentResponse> tree(@PathVariable String type, @PathVariable long id) {
        return comments.tree(content(type, id));
    }

    private static ContentRef content(String type, long id) {
        return new ContentRef(ContentType.valueOf(type.toUpperCase(Locale.ROOT)), id);
    }
}
