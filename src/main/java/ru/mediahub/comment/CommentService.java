package ru.mediahub.comment;

import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import ru.mediahub.content.ContentDeleted;
import ru.mediahub.content.ContentLookup;
import ru.mediahub.content.ContentRef;
import ru.mediahub.error.NotFoundException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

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
        if (parentId != null && !comments.existsByIdAndContent(parentId, content)) {
            throw new NotFoundException("Родительский комментарий не найден");
        }

        var comment = new Comment(null, content, parentId, request.text(), request.metadata(),
                Instant.now().truncatedTo(ChronoUnit.MILLIS));
        return CommentResponse.from(comments.insert(comment));
    }

    List<CommentResponse> tree(ContentRef content) {
        requireContent(content);
        var discussion = comments.findAllByContentOrderByCreatedAtAscIdAsc(content);
        var nodes = new HashMap<String, CommentResponse>();
        for (Comment comment : discussion) {
            nodes.put(comment.id(), CommentResponse.from(comment));
        }

        var roots = new ArrayList<CommentResponse>();
        for (Comment comment : discussion) {
            var node = nodes.get(comment.id());
            if (comment.parentId() == null) {
                roots.add(node);
            } else {
                nodes.get(comment.parentId()).replies().add(node);
            }
        }
        return roots;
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
