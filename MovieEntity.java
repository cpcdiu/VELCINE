package com.velcine.entities;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "movies")
public class MovieEntity {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "tmdb_id", unique = true)
    private Integer tmdbId;
    @Column(nullable = false, unique = true)
    private String slug;
    @Column(nullable = false)
    private String title;
    @Column(name = "original_title")
    private String originalTitle;
    @Column(name = "full_synopsis", columnDefinition = "TEXT", nullable = false)
    private String fullSynopsis;
    @Column(name = "release_year", nullable = false)
    private Integer releaseYear;
    @Column(name = "content_type", nullable = false)
    private String contentType;
    @Column(name = "poster_url", nullable = false)
    private String posterUrl;
    @Column(name = "backdrop_url", nullable = false)
    private String backdropUrl;
    @Column(name = "verified_rating", precision = 3, scale = 1)
    private BigDecimal verifiedRating;
    @Column(name = "content_status", nullable = false)
    private String contentStatus = "DRAFT";

    public UUID getId() { return id; }
    public Integer getTmdbId() { return tmdbId; }
    public void setTmdbId(Integer tmdbId) { this.tmdbId = tmdbId; }
    public String getSlug() { return slug; }
    public void setSlug(String slug) { this.slug = slug; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getOriginalTitle() { return originalTitle; }
    public void setOriginalTitle(String originalTitle) { this.originalTitle = originalTitle; }
    public String getFullSynopsis() { return fullSynopsis; }
    public void setFullSynopsis(String fullSynopsis) { this.fullSynopsis = fullSynopsis; }
    public Integer getReleaseYear() { return releaseYear; }
    public void setReleaseYear(Integer releaseYear) { this.releaseYear = releaseYear; }
    public String getContentType() { return contentType; }
    public void setContentType(String contentType) { this.contentType = contentType; }
    public String getPosterUrl() { return posterUrl; }
    public void setPosterUrl(String posterUrl) { this.posterUrl = posterUrl; }
    public String getBackdropUrl() { return backdropUrl; }
    public void setBackdropUrl(String backdropUrl) { this.backdropUrl = backdropUrl; }
    public BigDecimal getVerifiedRating() { return verifiedRating; }
    public void setVerifiedRating(BigDecimal verifiedRating) { this.verifiedRating = verifiedRating; }
    public String getContentStatus() { return contentStatus; }
    public void setContentStatus(String contentStatus) { this.contentStatus = contentStatus; }
}
