package ru.mediahub.podcast;

import java.util.Comparator;
import java.util.List;

public record PodcastResponse(long id, String title, List<EpisodeResponse> episodes) {
    public record EpisodeResponse(int number, String title, String audioUrl, int durationSeconds) {
        static EpisodeResponse from(Episode episode) {
            return new EpisodeResponse(episode.getNumber(), episode.getTitle(), episode.getAudioUrl(), episode.getDurationSeconds());
        }
    }

    static PodcastResponse from(Podcast podcast) {
        return new PodcastResponse(podcast.getId(), podcast.getTitle(), episodesFrom(podcast));
    }

    static List<EpisodeResponse> episodesFrom(Podcast podcast) {
        return podcast.getEpisodes().stream()
                .sorted(Comparator.comparingInt(Episode::getNumber))
                .map(EpisodeResponse::from)
                .toList();
    }
}
