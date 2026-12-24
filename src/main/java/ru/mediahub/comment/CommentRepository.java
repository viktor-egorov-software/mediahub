package ru.mediahub.comment;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import ru.mediahub.content.ContentRef;

import java.util.List;
import java.util.Optional;

interface CommentRepository extends MongoRepository<Comment, String> {
    Optional<Comment> findByIdAndContent(String id, ContentRef content);

    Page<Comment> findByContentAndParentIdIsNullOrderByCreatedAtAscIdAsc(ContentRef content, Pageable pageable);

    List<Comment> findByContentAndRootIdInOrderByCreatedAtAscIdAsc(ContentRef content, List<String> rootIds);

    void deleteAllByContent(ContentRef content);
}
