package ru.mediahub.content;

import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

class ContentRefTest {
    @Test
    void distinguishesMaterialsByTypeAndId() {
        var refs = new HashSet<ContentRef>();
        refs.add(new ContentRef(ContentType.ARTICLES, 7));
        refs.add(new ContentRef(ContentType.VIDEOS, 7));
        refs.add(new ContentRef(ContentType.PODCASTS, 7));
        refs.add(new ContentRef(ContentType.ARTICLES, 8));

        assertThat(refs).hasSize(4).contains(new ContentRef(ContentType.ARTICLES, 7));
    }

    @Test
    void requiresType() {
        assertThatNullPointerException().isThrownBy(() -> new ContentRef(null, 7));
    }
}
