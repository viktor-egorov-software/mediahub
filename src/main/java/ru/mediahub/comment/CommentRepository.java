package ru.mediahub.comment;

import org.springframework.data.mongodb.repository.MongoRepository;
import ru.mediahub.content.ContentRef;

import java.util.List;

interface CommentRepository extends MongoRepository<Comment, String> {
    boolean existsByIdAndContent(String id, ContentRef content);

    List<Comment> findAllByContentOrderByCreatedAtAscIdAsc(ContentRef content);

    void deleteAllByContent(ContentRef content);
}
