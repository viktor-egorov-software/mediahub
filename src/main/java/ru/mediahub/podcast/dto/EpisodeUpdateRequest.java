package ru.mediahub.podcast.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.hibernate.validator.constraints.URL;

public record EpisodeUpdateRequest(
        @NotBlank String title,
        @NotBlank @URL String audioUrl,
        @NotNull @Positive Integer durationSeconds
) {
}
