package ru.mediahub.article;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

interface ArticleRepository extends JpaRepository<Article, Long> {
    Page<ArticleSummary> findAllBy(Pageable pageable);
}
