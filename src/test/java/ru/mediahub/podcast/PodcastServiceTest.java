package ru.mediahub.podcast;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;
import ru.mediahub.content.ContentDeleted;
import ru.mediahub.content.ContentRef;
import ru.mediahub.content.ContentType;
import ru.mediahub.error.NotFoundException;
import ru.mediahub.podcast.dto.EpisodeRequest;
import ru.mediahub.podcast.dto.EpisodeUpdateRequest;
import ru.mediahub.podcast.dto.PodcastRequest;
import ru.mediahub.podcast.dto.PodcastResponse.EpisodeResponse;
import ru.mediahub.podcast.dto.PodcastResponse;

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
    @Mock
    ApplicationEventPublisher events;
    @InjectMocks
    PodcastService service;

    private final EpisodeRequest first = new EpisodeRequest(1, "Первый", "https://example.org/1", 60);
    private final EpisodeRequest second = new EpisodeRequest(2, "Второй", "https://example.org/2", 90);
    private final EpisodeRequest updated = new EpisodeRequest(2, "Новый", "https://example.org/new", 120);

    private Podcast existingPodcast() {
        Podcast podcast = new Podcast("Подкаст", List.of(
                new Episode.Details(first.number(), first.title(), first.audioUrl(), first.durationSeconds()),
                new Episode.Details(second.number(), second.title(), second.audioUrl(), second.durationSeconds())));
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
    void addsAndReadsEpisodeInNumberOrder() {
        existingPodcast();
        var request = new EpisodeRequest(16, "Выпуск", "https://example.org/16", 30);

        var created = service.addEpisode(7, request);

        assertThat(created).isEqualTo(new EpisodeResponse(16, "Выпуск", "https://example.org/16", 30));
        assertThat(service.getEpisode(7, 16)).isEqualTo(created);
        assertThat(service.listEpisodes(7)).extracting(EpisodeResponse::number).containsExactly(1, 2, 16);
        assertThat(service.get(7).episodes()).isEqualTo(service.listEpisodes(7));
    }

    @Test
    void rejectsDuplicateEpisodeWithoutOverwritingExistingData() {
        existingPodcast();
        var before = service.get(7);

        assertThatThrownBy(() -> service.addEpisode(7, updated)).isInstanceOf(DuplicateEpisodeNumberException.class);

        assertThat(service.get(7)).isEqualTo(before);
    }

    @Test
    void replacesOnlySelectedEpisodeInPlace() {
        var podcast = existingPodcast();
        var original = podcast.getEpisode(2);
        var unchanged = service.getEpisode(7, 1);
        var request = new EpisodeUpdateRequest("Новый", "https://example.org/new", 120);

        var result = service.replaceEpisode(7, 2, request);

        assertThat(result).isEqualTo(new EpisodeResponse(2, "Новый", "https://example.org/new", 120));
        assertThat(podcast.getEpisode(2)).isSameAs(original);
        assertThat(service.listEpisodes(7)).containsExactly(unchanged, result);
    }

    @Test
    void deletesOnlySelectedEpisodeAndRejectsOperationsOnMissingNumber() {
        existingPodcast();
        var unchanged = service.getEpisode(7, 1);
        var request = new EpisodeUpdateRequest("Новый", "https://example.org/new", 120);

        service.deleteEpisode(7, 2);

        assertThatThrownBy(() -> service.getEpisode(7, 2)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.replaceEpisode(7, 2, request)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.deleteEpisode(7, 2)).isInstanceOf(NotFoundException.class);
        assertThat(service.listEpisodes(7)).containsExactly(unchanged);
    }

    @Test
    void rejectsEpisodeOperationsOnMissingPodcast() {
        var request = new EpisodeUpdateRequest("Новый", "https://example.org/new", 120);

        assertThatThrownBy(() -> service.addEpisode(7, first)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.listEpisodes(7)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.getEpisode(7, 1)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.replaceEpisode(7, 1, request)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.deleteEpisode(7, 1)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void deletesExistingPodcast() {
        var podcast = existingPodcast();

        service.delete(7);

        verify(repository).delete(podcast);
        verify(events).publishEvent(new ContentDeleted(new ContentRef(ContentType.PODCASTS, 7)));
    }

    @Test
    void rejectsOperationsOnMissingPodcast() {
        var request = new PodcastRequest("Подкаст", List.of());

        assertThatThrownBy(() -> service.get(7)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.replace(7, request)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.delete(7)).isInstanceOf(NotFoundException.class);
    }
}
