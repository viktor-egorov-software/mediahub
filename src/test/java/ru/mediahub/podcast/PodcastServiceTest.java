package ru.mediahub.podcast;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import ru.mediahub.error.NotFoundException;
import ru.mediahub.podcast.PodcastResponse.EpisodeResponse;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PodcastServiceTest {
    @Mock
    PodcastRepository repository;
    @InjectMocks
    PodcastService service;

    private final EpisodeRequest first = new EpisodeRequest(1, "Первый", "https://example.org/1", 60);
    private final EpisodeRequest second = new EpisodeRequest(2, "Второй", "https://example.org/2", 90);
    private final EpisodeRequest updated = new EpisodeRequest(2, "Новый", "https://example.org/new", 120);

    private Podcast existingPodcast() {
        Podcast podcast = new Podcast("Подкаст", List.of(first, second));
        ReflectionTestUtils.setField(podcast, "id", 7L);
        when(repository.findById(7L)).thenReturn(Optional.of(podcast));
        return podcast;
    }

    @Test
    void createsPodcastAndOrdersEpisodesByNumber() {
        var request = new PodcastRequest("Подкаст", List.of(new EpisodeRequest(16, "Выпуск", "https://example.org/16", 1), first));
        when(repository.save(any(Podcast.class))).thenAnswer(call -> {
            Podcast podcast = call.getArgument(0);
            ReflectionTestUtils.setField(podcast, "id", 7L);
            return podcast;
        });

        var result = service.create(request);

        assertThat(result.id()).isEqualTo(7);
        assertThat(result.episodes()).extracting(EpisodeResponse::number).containsExactly(1, 16);
    }

    @Test
    void updatesMatchingEpisodeInPlaceRemovesMissingAndAddsNew() {
        var podcast = existingPodcast();
        var original = podcast.getEpisodes().stream().filter(e -> e.getNumber() == 2).findFirst().orElseThrow();
        var third = new EpisodeRequest(3, "Третий", "https://example.org/3", 45);

        var result = service.replace(7, new PodcastRequest("Изменённый", List.of(third, updated)));

        assertThat(podcast.getEpisodes()).contains(original);
        assertThat(result).isEqualTo(new PodcastResponse(7, "Изменённый", List.of(
                new EpisodeResponse(2, "Новый", "https://example.org/new", 120),
                new EpisodeResponse(3, "Третий", "https://example.org/3", 45))));
        assertThat(service.get(7)).isEqualTo(result);
    }

    @Test
    void rejectsDuplicateNumbersBeforeSaving() {
        var request = new PodcastRequest("Подкаст", List.of(second, updated));

        assertThatThrownBy(() -> service.create(request)).isInstanceOf(DuplicateEpisodeNumberException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void rejectsDuplicateNumbersBeforeChangingTitleOrEpisodes() {
        existingPodcast();
        var before = service.get(7);
        var request = new PodcastRequest("Изменённый", List.of(updated, second));

        assertThatThrownBy(() -> service.replace(7, request)).isInstanceOf(DuplicateEpisodeNumberException.class);
        assertThat(service.get(7)).isEqualTo(before);
    }

    @Test
    void clearsEpisodesWithEmptyList() {
        existingPodcast();

        service.replace(7, new PodcastRequest("Подкаст", List.of()));

        assertThat(service.get(7).episodes()).isEmpty();
    }

    @Test
    void deletesExistingPodcast() {
        var podcast = existingPodcast();

        service.delete(7);

        verify(repository).delete(podcast);
    }

    @Test
    void rejectsOperationsOnMissingPodcast() {
        var request = new PodcastRequest("Подкаст", List.of());

        assertThatThrownBy(() -> service.get(7)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.replace(7, request)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.delete(7)).isInstanceOf(NotFoundException.class);
    }
}
