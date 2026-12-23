package ru.mediahub.podcast;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MapKey;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

@Entity
@Table(name = "podcasts")
class Podcast {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String title;

    @OneToMany(mappedBy = "podcast", cascade = CascadeType.ALL, orphanRemoval = true)
    @MapKey(name = "number")
    private Map<Integer, Episode> episodes = new HashMap<>();

    protected Podcast() {
    }

    Podcast(String title, List<EpisodeRequest> requests) {
        replace(title, requests);
    }

    void replace(String title, List<EpisodeRequest> requests) {
        var numbers = new HashSet<Integer>();
        for (var request : requests) {
            if (!numbers.add(request.number())) {
                throw new DuplicateEpisodeNumberException(request.number());
            }
        }

        this.title = title;
        episodes.keySet().retainAll(numbers);
        for (var request : requests) {
            Episode episode = episodes.computeIfAbsent(request.number(), number -> new Episode(this, number));
            episode.replace(request.title(), request.audioUrl(), request.durationSeconds());
        }
    }

    Long getId() {
        return id;
    }

    String getTitle() {
        return title;
    }

    Collection<Episode> getEpisodes() {
        return episodes.values();
    }
}
