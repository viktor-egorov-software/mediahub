package ru.mediahub.podcast;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import ru.mediahub.validation.HttpUrl;

public record EpisodeRequest(
        @NotNull @Positive Integer number,
        @NotBlank String title,
        @NotNull @HttpUrl String audioUrl,
        @NotNull @Positive Integer durationSeconds
) {
}
