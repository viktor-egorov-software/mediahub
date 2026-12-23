package ru.mediahub.podcast.dto;

import java.util.List;

public record PodcastResponse(long id, String title, List<EpisodeResponse> episodes) {
    public record EpisodeResponse(int number, String title, String audioUrl, int durationSeconds) {
    }
}
