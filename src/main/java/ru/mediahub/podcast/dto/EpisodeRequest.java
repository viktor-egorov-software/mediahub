package ru.mediahub.podcast.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.hibernate.validator.constraints.URL;

public record EpisodeRequest(
        @NotNull @Positive @Schema(minimum = "1") Integer number,
        @NotBlank String title,
        @NotBlank @URL @Schema(format = "uri", example = "https://example.org/audio.mp3") String audioUrl,
        @NotNull @Positive @Schema(minimum = "1") Integer durationSeconds
) {
}
