package ru.mediahub.podcast;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record PodcastRequest(
        @NotBlank String title,
        @NotNull List<@NotNull @Valid EpisodeRequest> episodes
) {
}
