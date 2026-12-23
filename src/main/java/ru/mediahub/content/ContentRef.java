package ru.mediahub.content;

import java.util.Objects;

public record ContentRef(ContentType type, long id) {
    public ContentRef {
        Objects.requireNonNull(type);
    }
}
