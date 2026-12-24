package ru.mediahub.podcast.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record PodcastRequest(
        @NotBlank String title,
        @Schema(description = "Номера эпизодов должны быть уникальны в пределах подкаста. Допускается пустой список.")
        @NotNull List<@NotNull @Valid EpisodeRequest> episodes
) {
}
