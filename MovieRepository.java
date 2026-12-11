package com.velcine.repositories;

import com.velcine.entities.MovieEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MovieRepository extends JpaRepository<MovieEntity, UUID> {
    Optional<MovieEntity> findBySlug(String slug);
    Optional<MovieEntity> findByTmdbId(Integer tmdbId);
    boolean existsByTitleIgnoreCaseAndReleaseYear(String title, Integer releaseYear);
    List<MovieEntity> findByContentStatusOrderByReleaseYearDesc(String contentStatus);
}
