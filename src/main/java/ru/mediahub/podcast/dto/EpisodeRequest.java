package ru.mediahub.podcast.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.hibernate.validator.constraints.URL;

public record EpisodeRequest(
        @NotNull @Positive Integer number,
        @NotBlank String title,
        @NotBlank @URL String audioUrl,
        @NotNull @Positive Integer durationSeconds
) {
}
