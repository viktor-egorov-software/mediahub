package ru.mediahub.podcast;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MapKey;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import ru.mediahub.error.NotFoundException;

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

    Podcast(String title, List<Episode.Details> incoming) {
        replace(title, incoming);
    }

    void replace(String title, List<Episode.Details> incoming) {
        var numbers = new HashSet<Integer>();
        for (var details : incoming) {
            if (!numbers.add(details.number())) {
                throw new DuplicateEpisodeNumberException(details.number(), "episodes");
            }
        }

        this.title = title;
        episodes.keySet().retainAll(numbers);
        for (var details : incoming) {
            Episode episode = episodes.computeIfAbsent(details.number(), number -> new Episode(this, number));
            episode.replace(details.title(), details.audioUrl(), details.durationSeconds());
        }
    }

    Episode addEpisode(Episode.Details details) {
        if (episodes.containsKey(details.number())) {
            throw new DuplicateEpisodeNumberException(details.number(), "number");
        }
        Episode episode = new Episode(this, details.number());
        episode.replace(details.title(), details.audioUrl(), details.durationSeconds());
        episodes.put(details.number(), episode);
        return episode;
    }

    Episode getEpisode(int number) {
        Episode episode = episodes.get(number);
        if (episode == null) {
            throw new NotFoundException("Эпизод " + number + " подкаста с id " + id + " не найден");
        }
        return episode;
    }

    Episode replaceEpisode(Episode.Details details) {
        Episode episode = getEpisode(details.number());
        episode.replace(details.title(), details.audioUrl(), details.durationSeconds());
        return episode;
    }

    void deleteEpisode(int number) {
        getEpisode(number);
        episodes.remove(number);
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
