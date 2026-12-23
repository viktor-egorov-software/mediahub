package ru.mediahub.comment;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

record CommentResponse(String id, String text, Map<String, Object> metadata, Instant createdAt,
                       List<CommentResponse> replies) {
    static CommentResponse from(Comment comment) {
        return new CommentResponse(comment.id(), comment.text(), comment.metadata(), comment.createdAt(), new ArrayList<>());
    }
}
