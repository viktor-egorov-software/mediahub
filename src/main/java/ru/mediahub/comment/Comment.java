package ru.mediahub.comment;

import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.MongoId;
import ru.mediahub.content.ContentRef;

import java.time.Instant;
import java.util.Map;

@Document("comments")
@CompoundIndex(def = "{'content': 1, 'parentId': 1, 'createdAt': 1, '_id': 1}")
@CompoundIndex(def = "{'content': 1, 'rootId': 1, 'createdAt': 1, '_id': 1}")
record Comment(@MongoId String id, ContentRef content, String parentId, String rootId, String text,
               Map<String, Object> metadata, Instant createdAt) {
}
