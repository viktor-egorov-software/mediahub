package ru.mediahub.video;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;
import ru.mediahub.content.ContentDeleted;
import ru.mediahub.content.ContentRef;
import ru.mediahub.content.ContentType;
import ru.mediahub.error.NotFoundException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VideoServiceTest {
    @Mock
    VideoRepository repository;
    @Mock
    ApplicationEventPublisher events;
    @InjectMocks
    VideoService service;

    private final VideoRequest request = new VideoRequest("Заголовок", "https://example.org/video", 60);
    private final VideoResponse response = new VideoResponse(7, "Заголовок", "https://example.org/video", 60);

    private Video stored(Video video) {
        ReflectionTestUtils.setField(video, "id", 7L);
        return video;
    }

    @Test
    void returnsSavedVideo() {
        when(repository.save(any(Video.class))).thenAnswer(call -> stored(call.getArgument(0)));

        assertThat(service.create(request)).isEqualTo(response);
    }

    @Test
    void listsAllFieldsAndPreservesPagination() {
        Video video = stored(new Video(request.title(), request.url(), request.durationSeconds()));
        PageRequest page = PageRequest.of(1, 1);
        when(repository.findAll(page)).thenReturn(new PageImpl<>(List.of(video), page, 3));

        var result = service.list(page);

        assertThat(result.getContent()).containsExactly(response);
        assertThat(result.getPageable()).isEqualTo(page);
        assertThat(result.getTotalElements()).isEqualTo(3);
    }

    @Test
    void readsAndDeletesExistingVideo() {
        Video video = stored(new Video("Заголовок", "https://example.org/video", 60));
        when(repository.findById(7L)).thenReturn(Optional.of(video));

        assertThat(service.get(7)).isEqualTo(response);
        service.delete(7);
        verify(repository).delete(video);
        verify(events).publishEvent(new ContentDeleted(new ContentRef(ContentType.VIDEOS, 7)));
    }

    @Test
    void replacesAllFieldsOfExistingVideo() {
        Video video = stored(new Video("A", "http://example.org/old", 20));
        when(repository.findById(7L)).thenReturn(Optional.of(video));
        when(repository.save(video)).thenReturn(video);

        assertThat(service.replace(7, request)).isEqualTo(response);
        assertThat(VideoResponse.from(video)).isEqualTo(response);
        verify(repository).save(video);
    }

    @Test
    void rejectsOperationsOnMissingVideo() {
        assertThatThrownBy(() -> service.get(7)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.replace(7, request)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.delete(7)).isInstanceOf(NotFoundException.class);
    }
}
