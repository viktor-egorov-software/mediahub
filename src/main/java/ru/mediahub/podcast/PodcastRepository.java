package ru.mediahub.podcast;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.mediahub.podcast.dto.PodcastSummary;

public interface PodcastRepository extends JpaRepository<Podcast, Long> {
    Page<PodcastSummary> findAllBy(Pageable pageable);
}
