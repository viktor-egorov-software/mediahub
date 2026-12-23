package ru.mediahub.podcast;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "episodes")
class Episode {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Podcast podcast;
    private int number;
    private String title;
    private String audioUrl;
    private int durationSeconds;

    protected Episode() {
    }

    Episode(Podcast podcast, int number) {
        this.podcast = podcast;
        this.number = number;
    }

    void replace(String title, String audioUrl, int durationSeconds) {
        this.title = title;
        this.audioUrl = audioUrl;
        this.durationSeconds = durationSeconds;
    }

    int getNumber() {
        return number;
    }

    String getTitle() {
        return title;
    }

    String getAudioUrl() {
        return audioUrl;
    }

    int getDurationSeconds() {
        return durationSeconds;
    }

    record Details(int number, String title, String audioUrl, int durationSeconds) {
    }
}
