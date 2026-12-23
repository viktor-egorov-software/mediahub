package ru.mediahub.podcast;

import java.util.Comparator;
import java.util.List;

public record PodcastResponse(long id, String title, List<EpisodeResponse> episodes) {
    public record EpisodeResponse(int number, String title, String audioUrl, int durationSeconds) {
    }

    static PodcastResponse from(Podcast podcast) {
        return new PodcastResponse(podcast.getId(), podcast.getTitle(), podcast.getEpisodes().stream()
                .sorted(Comparator.comparingInt(Episode::getNumber))
                .map(e -> new EpisodeResponse(e.getNumber(), e.getTitle(), e.getAudioUrl(), e.getDurationSeconds()))
                .toList());
    }
}
