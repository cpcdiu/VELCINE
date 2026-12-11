import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * VELCINE — Global Cinematic Entertainment Platform (Java 21 OOP Core & REST Server)
 * "Beyond the Screen. Every Story. Every World."
 *
 * Demonstrates complete Object-Oriented Programming architecture:
 *  - Abstraction & Inheritance : MediaContent -> FeatureFilm, TvSeries, AnimeFilm, Documentary
 *  - Interfaces & Polymorphism : Playable, Searchable, Validatable, Recommendable
 *  - Encapsulation             : Private fields with validated getters/setters & immutable views
 *  - Custom Exception Hierarchy: VelcineException -> UnauthorizedAdminException,
 *                                InvalidTrailerUrlException, CopyrightViolationException, MediaNotFoundException
 *  - Service Layer             : CatalogService, UserService, WatchlistService, AdminStudioService
 *  - Built-in HTTP API Server  : Serves JSON endpoints with Referrer-Policy: strict-origin-when-cross-origin
 *
 * Zero external dependencies — compiles and runs directly in IntelliJ IDEA (JDK 17 / JDK 21+).
 */
public class VelcineApplication {

    // =========================================================================
    // 1. ENUMS & DOMAIN CONSTANTS
    // =========================================================================

    public enum Role {
        USER,
        ADMIN
    }

    public enum ContentType {
        FEATURE_FILM("Feature Film"),
        SHORT_FILM("Short Film"),
        TV_SERIES("TV Series"),
        WEB_SERIES("Web Series"),
        DRAMA("Drama"),
        ANIME("Anime"),
        ANIMATED_MOVIE("Animated Movie"),
        DOCUMENTARY("Documentary"),
        MINI_SERIES("Mini-Series"),
        CLASSIC_FILM("Classic Film");

        private final String displayName;

        ContentType(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    public enum TrailerType {
        OFFICIAL_TRAILER("Official Trailer"),
        TEASER("Teaser"),
        FINAL_TRAILER("Final Trailer"),
        BEHIND_THE_SCENES("Behind the Scenes");

        private final String label;

        TrailerType(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    public enum LicenseType {
        PUBLIC_DOMAIN,
        CREATIVE_COMMONS,
        LICENSED_PARTNER,
        FREE_AD_SUPPORTED
    }

    // =========================================================================
    // 2. CUSTOM EXCEPTION HIERARCHY (OOP Error Handling)
    // =========================================================================

    public static class VelcineException extends RuntimeException {
        private final int statusCode;

        public VelcineException(String message, int statusCode) {
            super(message);
            this.statusCode = statusCode;
        }

        public int getStatusCode() {
            return statusCode;
        }
    }

    public static class UnauthorizedAdminException extends VelcineException {
        public UnauthorizedAdminException(String message) {
            super(message, 403);
        }
    }

    public static class InvalidTrailerUrlException extends VelcineException {
        public InvalidTrailerUrlException(String message) {
            super(message, 422);
        }
    }

    public static class CopyrightViolationException extends VelcineException {
        public CopyrightViolationException(String message) {
            super(message, 422);
        }
    }

    public static class MediaNotFoundException extends VelcineException {
        public MediaNotFoundException(String message) {
            super(message, 404);
        }
    }

    // =========================================================================
    // 3. INTERFACES (Abstraction & Polymorphism)
    // =========================================================================

    public interface Playable {
        String getPlaybackSummary();
        boolean hasOfficialTrailer();
        boolean hasAuthorizedFullStream();
    }

    public interface Searchable {
        boolean matchesQuery(String keyword);
    }

    public interface Validatable {
        void validate();
    }

    public interface Recommendable {
        double calculateRelevanceScore(Set<String> preferredGenres, Set<String> preferredCountries);
    }

    // =========================================================================
    // 4. TRAILER & COPYRIGHT-SAFE STREAMING MODELS
    // =========================================================================

    public static final class YouTubeTrailer implements Validatable {
        private static final Pattern YOUTUBE_ID_PATTERN = Pattern.compile(
                "(?:youtu\\.be/|youtube\\.com/(?:watch\\?.*v=|embed/|shorts/|v/)|^)([A-Za-z0-9_-]{11})(?:[&?/].*)?$"
        );

        private final String trailerId;
        private final String videoId;
        private final String videoTitle;
        private final String provider;
        private final String language;
        private final TrailerType trailerType;
        private final boolean officialVerified;
        private final LocalDate publishedDate;

        public YouTubeTrailer(
                String rawUrlOrId,
                String videoTitle,
                String language,
                TrailerType trailerType,
                boolean officialVerified,
                LocalDate publishedDate
        ) {
            this.trailerId = "TRL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
            this.videoId = extractAndValidateVideoId(rawUrlOrId);
            this.videoTitle = Objects.requireNonNull(videoTitle, "Trailer title is required").trim();
            this.provider = "YouTube";
            this.language = (language == null || language.isBlank()) ? "English" : language.trim();
            this.trailerType = trailerType == null ? TrailerType.OFFICIAL_TRAILER : trailerType;
            this.officialVerified = officialVerified;
            this.publishedDate = publishedDate == null ? LocalDate.now() : publishedDate;
            validate();
        }

        public static String extractAndValidateVideoId(String rawUrlOrId) {
            if (rawUrlOrId == null || rawUrlOrId.isBlank()) {
                throw new InvalidTrailerUrlException("YouTube URL or video ID cannot be empty.");
            }
            Matcher matcher = YOUTUBE_ID_PATTERN.matcher(rawUrlOrId.trim());
            if (!matcher.find()) {
                throw new InvalidTrailerUrlException("Invalid YouTube URL or 11-character video ID: " + rawUrlOrId);
            }
            return matcher.group(1);
        }

        @Override
        public void validate() {
            if (videoId.length() != 11) {
                throw new InvalidTrailerUrlException("YouTube video ID must be exactly 11 characters.");
            }
            if (videoTitle.isEmpty()) {
                throw new InvalidTrailerUrlException("Trailer title must not be empty.");
            }
        }

        /**
         * Builds an Error-153-safe YouTube IFrame embed URL with origin parameter.
         */
        public String buildSafeEmbedUrl(String origin) {
            String safeOrigin = (origin == null || origin.isBlank()) ? "https://velcine.github.io" : origin.trim();
            return "https://www.youtube.com/embed/" + videoId
                    + "?enablejsapi=1&rel=0&modestbranding=0&origin=" + safeOrigin;
        }

        public String getOfficialWatchUrl() {
            return "https://www.youtube.com/watch?v=" + videoId;
        }

        public String getThumbnailUrl() {
            return "https://i.ytimg.com/vi/" + videoId + "/hqdefault.jpg";
        }

        /**
         * Smart fallback handler for YouTube player error codes (153, 101, 150, 100, 2, 5).
         */
        public Map<String, String> buildFallbackPayload(int youtubeErrorCode) {
            String reason;
            switch (youtubeErrorCode) {
                case 153:
                    reason = "YouTube Error 153: Strict Referer/Origin header required by viewer environment.";
                    break;
                case 101:
                case 150:
                    reason = "Embedding disabled by copyright holder. Watch directly on YouTube.";
                    break;
                case 100:
                    reason = "Trailer video is private or has been removed.";
                    break;
                default:
                    reason = "Playback unavailable in embedded player (Code " + youtubeErrorCode + ").";
            }
            Map<String, String> fallback = new LinkedHashMap<>();
            fallback.put("errorCode", String.valueOf(youtubeErrorCode));
            fallback.put("message", reason);
            fallback.put("thumbnailUrl", getThumbnailUrl());
            fallback.put("openOnYouTubeUrl", getOfficialWatchUrl());
            return fallback;
        }

        public String getTrailerId() { return trailerId; }
        public String getVideoId() { return videoId; }
        public String getVideoTitle() { return videoTitle; }
        public String getProvider() { return provider; }
        public String getLanguage() { return language; }
        public TrailerType getTrailerType() { return trailerType; }
        public boolean isOfficialVerified() { return officialVerified; }
        public LocalDate getPublishedDate() { return publishedDate; }

        public String toJson() {
            return "{"
                    + "\"trailerId\":\"" + escapeJson(trailerId) + "\","
                    + "\"videoId\":\"" + escapeJson(videoId) + "\","
                    + "\"videoTitle\":\"" + escapeJson(videoTitle) + "\","
                    + "\"provider\":\"" + escapeJson(provider) + "\","
                    + "\"language\":\"" + escapeJson(language) + "\","
                    + "\"trailerType\":\"" + escapeJson(trailerType.getLabel()) + "\","
                    + "\"officialVerified\":" + officialVerified + ","
                    + "\"watchUrl\":\"" + escapeJson(getOfficialWatchUrl()) + "\","
                    + "\"embedUrl\":\"" + escapeJson(buildSafeEmbedUrl("https://velcine.github.io")) + "\","
                    + "\"thumbnailUrl\":\"" + escapeJson(getThumbnailUrl()) + "\""
                    + "}";
        }
    }

    public static final class StreamingSource implements Validatable {
        private final String sourceUrl;
        private final String format; // HLS, MP4, DASH
        private final String quality; // 4K, 1080p, 720p
        private final LicenseType licenseType;
        private final String licenseHolder;

        public StreamingSource(String sourceUrl, String format, String quality,
                               LicenseType licenseType, String licenseHolder) {
            this.sourceUrl = Objects.requireNonNull(sourceUrl, "Stream URL is required").trim();
            this.format = format == null ? "MP4" : format.trim().toUpperCase(Locale.ROOT);
            this.quality = quality == null ? "1080p" : quality.trim();
            this.licenseType = Objects.requireNonNull(licenseType, "License type is required");
            this.licenseHolder = licenseHolder == null ? "Authorized Licensor" : licenseHolder.trim();
            validate();
        }

        @Override
        public void validate() {
            String lower = sourceUrl.toLowerCase(Locale.ROOT);
            if (lower.contains("youtube.com") || lower.contains("youtu.be")) {
                throw new CopyrightViolationException(
                        "Policy Violation: YouTube trailer URLs cannot be used as full-length movie streaming sources."
                );
            }
            if (!(lower.startsWith("https://") || lower.startsWith("http://"))) {
                throw new CopyrightViolationException("Streaming source must be a valid HTTP/HTTPS URL.");
            }
        }

        public String getSourceUrl() { return sourceUrl; }
        public String getFormat() { return format; }
        public String getQuality() { return quality; }
        public LicenseType getLicenseType() { return licenseType; }
        public String getLicenseHolder() { return licenseHolder; }

        public String toJson() {
            return "{"
                    + "\"sourceUrl\":\"" + escapeJson(sourceUrl) + "\","
                    + "\"format\":\"" + escapeJson(format) + "\","
                    + "\"quality\":\"" + escapeJson(quality) + "\","
                    + "\"licenseType\":\"" + licenseType.name() + "\","
                    + "\"licenseHolder\":\"" + escapeJson(licenseHolder) + "\""
                    + "}";
        }
    }

    // =========================================================================
    // 5. ABSTRACT MEDIA HIERARCHY (Inheritance & Polymorphism)
    // =========================================================================

    public abstract static class MediaContent implements Playable, Searchable, Recommendable {
        private final String id;
        private String title;
        private String originalTitle;
        private int releaseYear;
        private String director;
        private String synopsis;
        private double rating;
        private long viewCount;
        private boolean featured;
        private final ContentType contentType;
        private final Set<String> genres = new LinkedHashSet<>();
        private final Set<String> countries = new LinkedHashSet<>();
        private final Set<String> languages = new LinkedHashSet<>();
        private final List<String> cast = new ArrayList<>();
        private YouTubeTrailer trailer;
        private StreamingSource authorizedStream;

        protected MediaContent(
                String id,
                String title,
                String originalTitle,
                int releaseYear,
                String director,
                String synopsis,
                double rating,
                ContentType contentType
        ) {
            this.id = id;
            this.title = Objects.requireNonNull(title, "Title is required");
            this.originalTitle = originalTitle == null ? title : originalTitle;
            this.releaseYear = releaseYear;
            this.director = director == null ? "Unknown" : director;
            this.synopsis = synopsis == null ? "" : synopsis;
            this.rating = Math.max(0.0, Math.min(10.0, rating));
            this.contentType = Objects.requireNonNull(contentType, "ContentType is required");
            this.viewCount = 0;
        }

        public abstract String getContentBadge();

        public abstract int getTotalDurationMinutes();

        @Override
        public boolean hasOfficialTrailer() {
            return trailer != null && trailer.isOfficialVerified();
        }

        @Override
        public boolean hasAuthorizedFullStream() {
            return authorizedStream != null;
        }

        @Override
        public boolean matchesQuery(String keyword) {
            if (keyword == null || keyword.isBlank()) {
                return true;
            }
            String q = keyword.toLowerCase(Locale.ROOT).trim();
            return title.toLowerCase(Locale.ROOT).contains(q)
                    || originalTitle.toLowerCase(Locale.ROOT).contains(q)
                    || director.toLowerCase(Locale.ROOT).contains(q)
                    || synopsis.toLowerCase(Locale.ROOT).contains(q)
                    || contentType.getDisplayName().toLowerCase(Locale.ROOT).contains(q)
                    || genres.stream().anyMatch(g -> g.toLowerCase(Locale.ROOT).contains(q))
                    || countries.stream().anyMatch(c -> c.toLowerCase(Locale.ROOT).contains(q))
                    || cast.stream().anyMatch(a -> a.toLowerCase(Locale.ROOT).contains(q));
        }

        @Override
        public double calculateRelevanceScore(Set<String> preferredGenres, Set<String> preferredCountries) {
            double score = rating * 10.0;
            if (preferredGenres != null) {
                for (String g : genres) {
                    if (preferredGenres.contains(g.toLowerCase(Locale.ROOT))) {
                        score += 15.0;
                    }
                }
            }
            if (preferredCountries != null) {
                for (String c : countries) {
                    if (preferredCountries.contains(c.toLowerCase(Locale.ROOT))) {
                        score += 12.0;
                    }
                }
            }
            if (featured) {
                score += 8.0;
            }
            score += Math.min(10.0, Math.log10(viewCount + 1) * 2.0);
            return Math.round(score * 100.0) / 100.0;
        }

        public void incrementViews() {
            this.viewCount++;
        }

        // Fluent metadata builders
        public MediaContent addGenres(String... items) {
            genres.addAll(Arrays.asList(items));
            return this;
        }

        public MediaContent addCountries(String... items) {
            countries.addAll(Arrays.asList(items));
            return this;
        }

        public MediaContent addLanguages(String... items) {
            languages.addAll(Arrays.asList(items));
            return this;
        }

        public MediaContent addCast(String... actors) {
            cast.addAll(Arrays.asList(actors));
            return this;
        }

        public MediaContent setTrailer(YouTubeTrailer trailer) {
            this.trailer = trailer;
            return this;
        }

        public MediaContent setAuthorizedStream(StreamingSource stream) {
            this.authorizedStream = stream;
            return this;
        }

        public MediaContent setFeatured(boolean featured) {
            this.featured = featured;
            return this;
        }

        public MediaContent setViewCount(long viewCount) {
            this.viewCount = Math.max(0, viewCount);
            return this;
        }

        // Getters
        public String getId() { return id; }
        public String getTitle() { return title; }
        public String getOriginalTitle() { return originalTitle; }
        public int getReleaseYear() { return releaseYear; }
        public String getDirector() { return director; }
        public String getSynopsis() { return synopsis; }
        public double getRating() { return rating; }
        public long getViewCount() { return viewCount; }
        public boolean isFeatured() { return featured; }
        public ContentType getContentType() { return contentType; }
        public Set<String> getGenres() { return Collections.unmodifiableSet(genres); }
        public Set<String> getCountries() { return Collections.unmodifiableSet(countries); }
        public Set<String> getLanguages() { return Collections.unmodifiableSet(languages); }
        public List<String> getCast() { return Collections.unmodifiableList(cast); }
        public Optional<YouTubeTrailer> getTrailer() { return Optional.ofNullable(trailer); }
        public Optional<StreamingSource> getAuthorizedStream() { return Optional.ofNullable(authorizedStream); }

        public String toJson() {
            return "{"
                    + "\"id\":\"" + escapeJson(id) + "\","
                    + "\"title\":\"" + escapeJson(title) + "\","
                    + "\"originalTitle\":\"" + escapeJson(originalTitle) + "\","
                    + "\"releaseYear\":" + releaseYear + ","
                    + "\"director\":\"" + escapeJson(director) + "\","
                    + "\"contentType\":\"" + escapeJson(contentType.getDisplayName()) + "\","
                    + "\"badge\":\"" + escapeJson(getContentBadge()) + "\","
                    + "\"durationMinutes\":" + getTotalDurationMinutes() + ","
                    + "\"rating\":" + rating + ","
                    + "\"viewCount\":" + viewCount + ","
                    + "\"featured\":" + featured + ","
                    + "\"genres\":" + toJsonArray(genres) + ","
                    + "\"countries\":" + toJsonArray(countries) + ","
                    + "\"languages\":" + toJsonArray(languages) + ","
                    + "\"trailer\":" + (trailer == null ? "null" : trailer.toJson()) + ","
                    + "\"authorizedStream\":" + (authorizedStream == null ? "null" : authorizedStream.toJson())
                    + "}";
        }
    }

    public static class FeatureFilm extends MediaContent {
        private final int runtimeMinutes;
        private final String ageRating;

        public FeatureFilm(String id, String title, String originalTitle, int releaseYear,
                           String director, String synopsis, double rating,
                           int runtimeMinutes, String ageRating) {
            super(id, title, originalTitle, releaseYear, director, synopsis, rating, ContentType.FEATURE_FILM);
            this.runtimeMinutes = runtimeMinutes;
            this.ageRating = ageRating;
        }

        @Override
        public String getContentBadge() {
            return "FEATURE FILM • " + ageRating + " • " + runtimeMinutes + "m";
        }

        @Override
        public int getTotalDurationMinutes() {
            return runtimeMinutes;
        }

        @Override
        public String getPlaybackSummary() {
            return getTitle() + " (" + getReleaseYear() + ") | " + runtimeMinutes + " min | "
                    + (hasAuthorizedFullStream() ? "Full Stream Available" : "Official Trailer Only");
        }
    }

    public static class AnimeFilm extends MediaContent {
        private final int runtimeMinutes;
        private final String animationStudio;

        public AnimeFilm(String id, String title, String originalTitle, int releaseYear,
                         String director, String synopsis, double rating,
                         int runtimeMinutes, String animationStudio) {
            super(id, title, originalTitle, releaseYear, director, synopsis, rating, ContentType.ANIME);
            this.runtimeMinutes = runtimeMinutes;
            this.animationStudio = animationStudio;
        }

        @Override
        public String getContentBadge() {
            return "ANIME • " + animationStudio + " • " + runtimeMinutes + "m";
        }

        @Override
        public int getTotalDurationMinutes() {
            return runtimeMinutes;
        }

        @Override
        public String getPlaybackSummary() {
            return getTitle() + " by " + animationStudio + " (" + getReleaseYear() + ") | " + runtimeMinutes + " min";
        }
    }

    public static class TvSeries extends MediaContent {
        private final int seasonCount;
        private final int episodeCount;
        private final int avgEpisodeMinutes;

        public TvSeries(String id, String title, String originalTitle, int releaseYear,
                        String director, String synopsis, double rating,
                        int seasonCount, int episodeCount, int avgEpisodeMinutes) {
            super(id, title, originalTitle, releaseYear, director, synopsis, rating, ContentType.TV_SERIES);
            this.seasonCount = seasonCount;
            this.episodeCount = episodeCount;
            this.avgEpisodeMinutes = avgEpisodeMinutes;
        }

        @Override
        public String getContentBadge() {
            return "SERIES • " + seasonCount + " Season(s) • " + episodeCount + " Episodes";
        }

        @Override
        public int getTotalDurationMinutes() {
            return episodeCount * avgEpisodeMinutes;
        }

        @Override
        public String getPlaybackSummary() {
            return getTitle() + " (" + seasonCount + "S / " + episodeCount + "E, ~" + avgEpisodeMinutes + "m/ep)";
        }
    }

    public static class Documentary extends MediaContent {
        private final int runtimeMinutes;
        private final String subjectField;

        public Documentary(String id, String title, String originalTitle, int releaseYear,
                           String director, String synopsis, double rating,
                           int runtimeMinutes, String subjectField) {
            super(id, title, originalTitle, releaseYear, director, synopsis, rating, ContentType.DOCUMENTARY);
            this.runtimeMinutes = runtimeMinutes;
            this.subjectField = subjectField;
        }

        @Override
        public String getContentBadge() {
            return "DOCUMENTARY • " + subjectField + " • " + runtimeMinutes + "m";
        }

        @Override
        public int getTotalDurationMinutes() {
            return runtimeMinutes;
        }

        @Override
        public String getPlaybackSummary() {
            return getTitle() + " [" + subjectField + "] | " + runtimeMinutes + " min";
        }
    }

    // =========================================================================
    // 6. USER, WATCHLIST & VIEWING HISTORY MODELS
    // =========================================================================

    public static final class UserAccount {
        private final String userId;
        private final String fullName;
        private final String email;
        private final String passwordHash;
        private final Role role;
        private final Set<String> favoriteGenres = new HashSet<>();
        private final Set<String> favoriteCountries = new HashSet<>();

        public UserAccount(String fullName, String email, String rawPassword, Role role) {
            this.userId = "USR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
            this.fullName = Objects.requireNonNull(fullName, "Name is required");
            this.email = Objects.requireNonNull(email, "Email is required").toLowerCase(Locale.ROOT);
            this.passwordHash = sha256(Objects.requireNonNull(rawPassword, "Password is required"));
            this.role = role == null ? Role.USER : role;
        }

        public boolean verifyPassword(String rawPassword) {
            return passwordHash.equals(sha256(rawPassword));
        }

        public UserAccount addPreferences(List<String> genres, List<String> countries) {
            genres.forEach(g -> favoriteGenres.add(g.toLowerCase(Locale.ROOT)));
            countries.forEach(c -> favoriteCountries.add(c.toLowerCase(Locale.ROOT)));
            return this;
        }

        public String getUserId() { return userId; }
        public String getFullName() { return fullName; }
        public String getEmail() { return email; }
        public Role getRole() { return role; }
        public Set<String> getFavoriteGenres() { return Collections.unmodifiableSet(favoriteGenres); }
        public Set<String> getFavoriteCountries() { return Collections.unmodifiableSet(favoriteCountries); }
    }

    public static final class ViewingHistoryRecord {
        private final String userId;
        private final String mediaId;
        private int progressSeconds;
        private final int totalSeconds;
        private Instant lastWatchedAt;

        public ViewingHistoryRecord(String userId, String mediaId, int progressSeconds, int totalSeconds) {
            this.userId = userId;
            this.mediaId = mediaId;
            this.totalSeconds = Math.max(1, totalSeconds);
            this.progressSeconds = Math.max(0, Math.min(progressSeconds, this.totalSeconds));
            this.lastWatchedAt = Instant.now();
        }

        public void updateProgress(int newSeconds) {
            this.progressSeconds = Math.max(0, Math.min(newSeconds, totalSeconds));
            this.lastWatchedAt = Instant.now();
        }

        public double getCompletionPercent() {
            return Math.round((progressSeconds * 1000.0) / totalSeconds) / 10.0;
        }

        public String getUserId() { return userId; }
        public String getMediaId() { return mediaId; }
        public int getProgressSeconds() { return progressSeconds; }
        public Instant getLastWatchedAt() { return lastWatchedAt; }
    }

    // =========================================================================
    // 7. SERVICE LAYER (Catalog, Watchlist, Viewing History, Admin RBAC)
    // =========================================================================

    public static class CatalogService {
        private final Map<String, MediaContent> catalog = new LinkedHashMap<>();

        public void save(MediaContent media) {
            catalog.put(media.getId(), media);
        }

        public MediaContent getById(String id) {
            MediaContent media = catalog.get(id);
            if (media == null) {
                throw new MediaNotFoundException("Media not found with ID: " + id);
            }
            return media;
        }

        public List<MediaContent> findAll() {
            return new ArrayList<>(catalog.values());
        }

        public List<MediaContent> search(String query, String country, String genre, ContentType type) {
            return catalog.values().stream()
                    .filter(m -> m.matchesQuery(query))
                    .filter(m -> country == null || country.isBlank()
                            || m.getCountries().stream().anyMatch(c -> c.equalsIgnoreCase(country)))
                    .filter(m -> genre == null || genre.isBlank()
                            || m.getGenres().stream().anyMatch(g -> g.equalsIgnoreCase(genre)))
                    .filter(m -> type == null || m.getContentType() == type)
                    .sorted(Comparator.comparingDouble(MediaContent::getRating).reversed())
                    .collect(Collectors.toList());
        }

        public List<MediaContent> getRecommendationsFor(UserAccount user, int limit) {
            return catalog.values().stream()
                    .sorted((a, b) -> Double.compare(
                            b.calculateRelevanceScore(user.getFavoriteGenres(), user.getFavoriteCountries()),
                            a.calculateRelevanceScore(user.getFavoriteGenres(), user.getFavoriteCountries())
                    ))
                    .limit(limit)
                    .collect(Collectors.toList());
        }

        /**
         * Dynamically builds global taxonomy from catalog metadata (zero hardcoded country/genre limits).
         */
        public Map<String, Set<String>> getDynamicTaxonomy() {
            Set<String> countries = new LinkedHashSet<>();
            Set<String> genres = new LinkedHashSet<>();
            Set<String> types = new LinkedHashSet<>();
            for (MediaContent m : catalog.values()) {
                countries.addAll(m.getCountries());
                genres.addAll(m.getGenres());
                types.add(m.getContentType().getDisplayName());
            }
            Map<String, Set<String>> taxonomy = new LinkedHashMap<>();
            taxonomy.put("countries", countries);
            taxonomy.put("genres", genres);
            taxonomy.put("contentTypes", types);
            return taxonomy;
        }

        public boolean deleteById(String id) {
            return catalog.remove(id) != null;
        }
    }

    public static class UserEngagementService {
        private final Map<String, Set<String>> watchlists = new ConcurrentHashMap<>();
        private final Map<String, Map<String, ViewingHistoryRecord>> history = new ConcurrentHashMap<>();

        public void addToWatchlist(String userId, String mediaId) {
            watchlists.computeIfAbsent(userId, k -> new LinkedHashSet<>()).add(mediaId);
        }

        public boolean removeFromWatchlist(String userId, String mediaId) {
            Set<String> list = watchlists.get(userId);
            return list != null && list.remove(mediaId);
        }

        public Set<String> getWatchlist(String userId) {
            return Collections.unmodifiableSet(watchlists.getOrDefault(userId, Collections.emptySet()));
        }

        public ViewingHistoryRecord recordWatchProgress(String userId, MediaContent media, int progressSeconds) {
            media.incrementViews();
            Map<String, ViewingHistoryRecord> userMap = history.computeIfAbsent(userId, k -> new LinkedHashMap<>());
            ViewingHistoryRecord rec = userMap.get(media.getId());
            if (rec == null) {
                rec = new ViewingHistoryRecord(userId, media.getId(), progressSeconds, media.getTotalDurationMinutes() * 60);
                userMap.put(media.getId(), rec);
            } else {
                rec.updateProgress(progressSeconds);
            }
            return rec;
        }

        public List<ViewingHistoryRecord> getContinueWatching(String userId) {
            return history.getOrDefault(userId, Collections.emptyMap()).values().stream()
                    .filter(r -> r.getCompletionPercent() < 95.0)
                    .sorted(Comparator.comparing(ViewingHistoryRecord::getLastWatchedAt).reversed())
                    .collect(Collectors.toList());
        }
    }

    public static class AdminStudioService {
        private final CatalogService catalogService;

        public AdminStudioService(CatalogService catalogService) {
            this.catalogService = catalogService;
        }

        private void requireAdmin(UserAccount actor) {
            if (actor == null || actor.getRole() != Role.ADMIN) {
                throw new UnauthorizedAdminException("Admin role required to perform this studio operation.");
            }
        }

        public MediaContent publishMedia(UserAccount actor, MediaContent media) {
            requireAdmin(actor);
            catalogService.save(media);
            return media;
        }

        public YouTubeTrailer attachOfficialTrailer(UserAccount actor, String mediaId, YouTubeTrailer trailer) {
            requireAdmin(actor);
            MediaContent media = catalogService.getById(mediaId);
            media.setTrailer(trailer);
            return trailer;
        }

        public void removeMedia(UserAccount actor, String mediaId) {
            requireAdmin(actor);
            if (!catalogService.deleteById(mediaId)) {
                throw new MediaNotFoundException("Cannot delete — media ID not found: " + mediaId);
            }
        }

        public Map<String, Object> getStudioAnalytics(UserAccount actor) {
            requireAdmin(actor);
            List<MediaContent> all = catalogService.findAll();
            long verifiedTrailers = all.stream().filter(MediaContent::hasOfficialTrailer).count();
            long authorizedStreams = all.stream().filter(MediaContent::hasAuthorizedFullStream).count();
            long totalViews = all.stream().mapToLong(MediaContent::getViewCount).sum();
            Map<String, Object> stats = new LinkedHashMap<>();
            stats.put("totalTitles", all.size());
            stats.put("verifiedOfficialTrailers", verifiedTrailers);
            stats.put("authorizedFullStreams", authorizedStreams);
            stats.put("totalViews", totalViews);
            stats.put("countriesCovered", catalogService.getDynamicTaxonomy().get("countries").size());
            stats.put("genresCovered", catalogService.getDynamicTaxonomy().get("genres").size());
            return stats;
        }
    }

    // =========================================================================
    // 8. SEED GLOBAL CATALOG (Verified Official YouTube IDs & CC-BY Streams)
    // =========================================================================

    public static CatalogService createSeededCatalog() {
        CatalogService catalog = new CatalogService();

        catalog.save(new FeatureFilm(
                "MOV-001", "Dune: Part Two", "Dune: Part Two", 2024,
                "Denis Villeneuve",
                "Paul Atreides unites with Chani and the Fremen while seeking revenge against the conspirators who destroyed his family.",
                8.8, 166, "PG-13")
                .addGenres("Science Fiction", "Adventure", "Drama")
                .addCountries("United States", "Canada")
                .addLanguages("English")
                .addCast("Timothee Chalamet", "Zendaya", "Rebecca Ferguson")
                .setFeatured(true)
                .setViewCount(482100)
                .setTrailer(new YouTubeTrailer(
                        "https://www.youtube.com/watch?v=KkSwJylLINM",
                        "Dune: Part Two | Official Trailer",
                        "English", TrailerType.OFFICIAL_TRAILER, true, LocalDate.of(2023, 5, 3)
                )));

        catalog.save(new FeatureFilm(
                "MOV-002", "Parasite", "Gisaengchung", 2019,
                "Bong Joon-ho",
                "Greed and class discrimination threaten the newly formed symbiotic relationship between the wealthy Park family and the destitute Kim clan.",
                8.6, 132, "R")
                .addGenres("Thriller", "Drama", "Comedy")
                .addCountries("South Korea")
                .addLanguages("Korean")
                .addCast("Song Kang-ho", "Lee Sun-kyun", "Cho Yeo-jeong")
                .setFeatured(true)
                .setViewCount(391400)
                .setTrailer(new YouTubeTrailer(
                        "https://www.youtube.com/watch?v=QRkBjCGJ3Uc",
                        "Parasite | Official Trailer",
                        "Korean", TrailerType.OFFICIAL_TRAILER, true, LocalDate.of(2019, 8, 14)
                )));

        catalog.save(new FeatureFilm(
                "MOV-003", "Hawa", "Hawa", 2022,
                "Mejbaur Rahman Sumon",
                "Deep in the Bay of Bengal, a fishing trawler pulls up a mysterious woman in their net, unleashing dread and ancient folklore aboard.",
                8.2, 124, "PG-13")
                .addGenres("Mystery", "Drama", "Thriller")
                .addCountries("Bangladesh")
                .addLanguages("Bengali")
                .addCast("Chanchal Chowdhury", "Nazifa Tushi", "Sariful Razz")
                .setFeatured(true)
                .setViewCount(265800)
                .setTrailer(new YouTubeTrailer(
                        "https://www.youtube.com/watch?v=gQQOx7Vgg8w",
                        "Hawa | Official Trailer",
                        "Bengali", TrailerType.OFFICIAL_TRAILER, true, LocalDate.of(2022, 6, 7)
                )));

        catalog.save(new AnimeFilm(
                "ANI-004", "Suzume", "Suzume no Tojimari", 2022,
                "Makoto Shinkai",
                "A modern action adventure road story where a 17-year-old girl helps a mysterious young man close doors from the outer side that are releasing disasters across Japan.",
                8.3, 122, "CoMix Wave Films")
                .addGenres("Animation", "Fantasy", "Adventure")
                .addCountries("Japan")
                .addLanguages("Japanese")
                .addCast("Nanoka Hara", "Hokuto Matsumura")
                .setFeatured(true)
                .setViewCount(310900)
                .setTrailer(new YouTubeTrailer(
                        "https://www.youtube.com/watch?v=jG_XxJKjZ1o",
                        "Suzume | Official Trailer",
                        "Japanese", TrailerType.OFFICIAL_TRAILER, true, LocalDate.of(2023, 2, 14)
                )));

        catalog.save(new FeatureFilm(
                "MOV-005", "Tears of Steel", "Tears of Steel", 2012,
                "Ian Hubert",
                "In an apocalyptic Amsterdam, a group of warriors and scientists gather at the Oude Kerk to stage a crucial event from the past in a desperate attempt to rescue the world from destructive robots.",
                7.6, 12, "PG")
                .addGenres("Science Fiction", "Action")
                .addCountries("Netherlands", "United Kingdom")
                .addLanguages("English")
                .addCast("Derek de Lint", "Sergio Hasselbaink")
                .setViewCount(184200)
                .setTrailer(new YouTubeTrailer(
                        "https://www.youtube.com/watch?v=41hv2tW5Lc4",
                        "Tears of Steel | Official Trailer (Blender Open Movie)",
                        "English", TrailerType.OFFICIAL_TRAILER, true, LocalDate.of(2012, 9, 26)
                ))
                .setAuthorizedStream(new StreamingSource(
                        "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
                        "MP4", "1080p", LicenseType.CREATIVE_COMMONS, "Blender Foundation (CC-BY 3.0)"
                )));

        catalog.save(new Documentary(
                "DOC-006", "Sintel — Open Cinema", "Sintel", 2010,
                "Colin Levy",
                "A lonely young woman searches for a baby dragon she befriended, paired with Blender Foundation's open-cinema production chronicle.",
                8.1, 15, "Open-Source Animation")
                .addGenres("Animation", "Fantasy", "Documentary")
                .addCountries("Netherlands")
                .addLanguages("English")
                .setViewCount(149500)
                .setTrailer(new YouTubeTrailer(
                        "https://www.youtube.com/watch?v=pWcVeY-Gn6I",
                        "Sintel | Official Trailer",
                        "English", TrailerType.OFFICIAL_TRAILER, true, LocalDate.of(2010, 5, 13)
                ))
                .setAuthorizedStream(new StreamingSource(
                        "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
                        "MP4", "1080p", LicenseType.CREATIVE_COMMONS, "Blender Foundation (CC-BY 3.0)"
                )));

        catalog.save(new TvSeries(
                "SER-007", "Istanbul Shadow", "Istanbul Golgesi", 2024,
                "Emin Alper",
                "A neo-noir investigative drama weaving through Istanbul's historic districts and modern skyline as a detective uncovers an international art syndicate.",
                8.4, 2, 16, 52)
                .addGenres("Crime", "Mystery", "Drama")
                .addCountries("Turkey")
                .addLanguages("Turkish")
                .setViewCount(128400));

        return catalog;
    }

    // =========================================================================
    // 9. BUILT-IN REST API SERVER (Referrer-Policy: strict-origin-when-cross-origin)
    // =========================================================================

    public static HttpServer startApiServer(int port, CatalogService catalog, AdminStudioService adminService, UserAccount adminUser)
            throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);

        server.createContext("/api/health", exchange -> {
            String body = "{\"status\":\"UP\",\"platform\":\"VELCINE\",\"engine\":\"Java OOP REST Core\",\"referrerPolicy\":\"strict-origin-when-cross-origin\"}";
            sendJson(exchange, 200, body);
        });

        server.createContext("/api/movies", exchange -> {
            Map<String, String> params = parseQueryParams(exchange.getRequestURI().getRawQuery());
            List<MediaContent> results = catalog.search(
                    params.get("q"),
                    params.get("country"),
                    params.get("genre"),
                    null
            );
            String json = "[" + results.stream().map(MediaContent::toJson).collect(Collectors.joining(",")) + "]";
            sendJson(exchange, 200, json);
        });

        server.createContext("/api/trailers", exchange -> {
            String json = "[" + catalog.findAll().stream()
                    .filter(MediaContent::hasOfficialTrailer)
                    .map(m -> "{\"movieId\":\"" + escapeJson(m.getId()) + "\",\"title\":\"" + escapeJson(m.getTitle())
                            + "\",\"trailer\":" + m.getTrailer().get().toJson() + "}")
                    .collect(Collectors.joining(",")) + "]";
            sendJson(exchange, 200, json);
        });

        server.createContext("/api/admin/stats", exchange -> {
            Map<String, Object> stats = adminService.getStudioAnalytics(adminUser);
            StringBuilder sb = new StringBuilder("{");
            int i = 0;
            for (Map.Entry<String, Object> e : stats.entrySet()) {
                if (i++ > 0) sb.append(",");
                sb.append("\"").append(escapeJson(e.getKey())).append("\":").append(e.getValue());
            }
            sb.append("}");
            sendJson(exchange, 200, sb.toString());
        });

        server.setExecutor(null);
        server.start();
        return server;
    }

    private static void sendJson(HttpExchange exchange, int status, String json) throws IOException {
        Headers headers = exchange.getResponseHeaders();
        headers.set("Content-Type", "application/json; charset=UTF-8");
        headers.set("Access-Control-Allow-Origin", "*");
        headers.set("Referrer-Policy", "strict-origin-when-cross-origin");
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static Map<String, String> parseQueryParams(String rawQuery) {
        Map<String, String> map = new HashMap<>();
        if (rawQuery == null || rawQuery.isBlank()) return map;
        for (String pair : rawQuery.split("&")) {
            String[] kv = pair.split("=", 2);
            String key = URLDecoder.decode(kv[0], StandardCharsets.UTF_8);
            String val = kv.length > 1 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "";
            map.put(key, val);
        }
        return map;
    }

    // =========================================================================
    // 10. UTILITY HELPERS
    // =========================================================================

    private static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }

    private static String toJsonArray(Set<String> items) {
        return "[" + items.stream()
                .map(s -> "\"" + escapeJson(s) + "\"")
                .collect(Collectors.joining(",")) + "]";
    }

    // =========================================================================
    // 11. MAIN ENTRY POINT (Runs OOP Demo + Live HTTP API on Port 8080)
    // =========================================================================

    public static void main(String[] args) throws IOException {
        System.out.println("==================================================================");
        System.out.println("  VELCINE — GLOBAL CINEMATIC ENTERTAINMENT PLATFORM (JAVA OOP)");
        System.out.println("  Beyond the Screen. Every Story. Every World.");
        System.out.println("==================================================================");

        CatalogService catalog = createSeededCatalog();
        UserEngagementService engagement = new UserEngagementService();
        AdminStudioService adminStudio = new AdminStudioService(catalog);

        UserAccount admin = new UserAccount("VELCINE Studio Admin", "admin@velcine.io", "Admin@2026!", Role.ADMIN);
        UserAccount viewer = new UserAccount("Global Cinephile", "viewer@velcine.io", "Cinema@2026!", Role.USER)
                .addPreferences(Arrays.asList("Science Fiction", "Mystery", "Animation"),
                        Arrays.asList("Bangladesh", "Japan", "South Korea"));

        // 1. Polymorphic Catalog Listing
        System.out.println("\n[1] Global Multi-Country Catalog (" + catalog.findAll().size() + " titles):");
        for (MediaContent item : catalog.findAll()) {
            System.out.printf("  - %-22s | %-34s | %s%n",
                    item.getTitle(), item.getContentBadge(), item.getPlaybackSummary());
        }

        // 2. Personalized Recommendations
        System.out.println("\n[2] Top Personalized Recommendations for " + viewer.getFullName() + ":");
        for (MediaContent rec : catalog.getRecommendationsFor(viewer, 3)) {
            double score = rec.calculateRelevanceScore(viewer.getFavoriteGenres(), viewer.getFavoriteCountries());
            System.out.printf("  * %-22s (Relevance Score: %.2f) — Countries: %s%n",
                    rec.getTitle(), score, rec.getCountries());
        }

        // 3. Watchlist & Continue Watching
        MediaContent hawa = catalog.getById("MOV-003");
        engagement.addToWatchlist(viewer.getUserId(), hawa.getId());
        ViewingHistoryRecord progress = engagement.recordWatchProgress(viewer.getUserId(), hawa, 2700);
        System.out.printf("\n[3] Watchlist & Progress: Added '%s' | Watched %.1f%% (%d sec)%n",
                hawa.getTitle(), progress.getCompletionPercent(), progress.getProgressSeconds());

        // 4. Copyright-Safe Enforcement Demo
        System.out.println("\n[4] Copyright-Safe Validation Check:");
        try {
            new StreamingSource("https://www.youtube.com/watch?v=KkSwJylLINM", "MP4", "1080p",
                    LicenseType.PUBLIC_DOMAIN, "Invalid");
        } catch (CopyrightViolationException ex) {
            System.out.println("  [BLOCKED] " + ex.getMessage());
        }

        // 5. RBAC Enforcement Check
        try {
            adminStudio.removeMedia(viewer, "MOV-001");
        } catch (UnauthorizedAdminException ex) {
            System.out.println("  [RBAC BLOCKED] " + ex.getMessage());
        }

        // 6. Studio Analytics
        System.out.println("\n[5] Admin Studio Analytics: " + adminStudio.getStudioAnalytics(admin));

        // 7. Start Built-In REST API Server (auto-fallback if default port is busy)
        int requestedPort = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        HttpServer server;
        try {
            server = startApiServer(requestedPort, catalog, adminStudio, admin);
        } catch (java.net.BindException busy) {
            server = startApiServer(0, catalog, adminStudio, admin);
        }
        int activePort = server.getAddress().getPort();
        System.out.println("\n[6] VELCINE Java REST API Server running on http://localhost:" + activePort);
        System.out.println("    Endpoints: /api/health | /api/movies | /api/movies?country=Bangladesh | /api/trailers | /api/admin/stats");
    }
}