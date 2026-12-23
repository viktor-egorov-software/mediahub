package ru.mediahub.video;

import jakarta.validation.Validation;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class VideoRequestTest {
    @ParameterizedTest
    @ValueSource(strings = {"", " ", "/video", "//example.org/video"})
    void rejectsInvalidUrl(String url) {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var errors = factory.getValidator().validate(new VideoRequest("Видео", url, 1));

            assertThat(errors).extracting(error -> error.getPropertyPath().toString()).containsOnly("url");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://example.org/video", "ftp://example.org/video"})
    void acceptsValidUrl(String url) {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            assertThat(factory.getValidator().validate(new VideoRequest("Видео", url, 1))).isEmpty();
        }
    }
}
