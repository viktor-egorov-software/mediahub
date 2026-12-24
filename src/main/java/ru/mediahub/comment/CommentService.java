package ru.mediahub.comment;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import ru.mediahub.content.ContentDeleted;
import ru.mediahub.content.ContentLookup;
import ru.mediahub.content.ContentRef;
import ru.mediahub.error.NotFoundException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
class CommentService {
    private final CommentRepository comments;
    private final ContentLookup catalog;

    CommentService(CommentRepository comments, ContentLookup catalog) {
        this.comments = comments;
        this.catalog = catalog;
    }

    CommentResponse create(ContentRef content, String parentId, CommentRequest request) {
        requireContent(content);
        String rootId = null;
        if (parentId != null) {
            rootId = comments.findByIdAndContent(parentId, content)
                    .map(parent -> parent.parentId() == null ? parent.id() : parent.rootId())
                    .orElseThrow(() -> new NotFoundException("Родительский комментарий не найден"));
        }

        var comment = new Comment(null, content, parentId, rootId, request.text(), request.metadata(),
                Instant.now().truncatedTo(ChronoUnit.MILLIS));
        return CommentResponse.from(comments.insert(comment), List.of());
    }

    Page<CommentResponse> tree(ContentRef content, Pageable pageable) {
        requireContent(content);
        var roots = comments.findByContentAndParentIdIsNullOrderByCreatedAtAscIdAsc(content, pageable);
        var ids = roots.stream().map(Comment::id).toList();
        if (ids.isEmpty()) {
            return roots.map(root -> CommentResponse.from(root, List.of()));
        }
        var children = comments.findByContentAndRootIdInOrderByCreatedAtAscIdAsc(content, ids).stream()
                .collect(Collectors.groupingBy(Comment::parentId));
        return roots.map(root -> response(root, children));
    }

    private CommentResponse response(Comment comment, Map<String, List<Comment>> children) {
        var replies = new ArrayList<CommentResponse>();
        for (var child : children.getOrDefault(comment.id(), List.of())) {
            replies.add(response(child, children));
        }
        return CommentResponse.from(comment, replies);
    }

    private void requireContent(ContentRef content) {
        if (!catalog.exists(content)) {
            throw new NotFoundException("Материал с id " + content.id() + " не найден");
        }
    }

    @TransactionalEventListener
    void onContentDeleted(ContentDeleted event) {
        comments.deleteAllByContent(event.content());
    }
}
