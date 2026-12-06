package com.argha.url_shortener.service;

import com.argha.url_shortener.dto.ShortUrlResponse;
import com.argha.url_shortener.entity.Url;
import com.argha.url_shortener.repository.UrlRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Optional;

@Service
public class UrlService {
    private final UrlRepository urlRepository;
    private final Sha256ShortCodeGenerator generator;
    private final String baseUrl;
    private final String contextPath;
    private final int maxRetries;

    public UrlService(
            UrlRepository urlRepository,
            Sha256ShortCodeGenerator generator,
            @Value("${app.base-url:http://localhost:8010}") String baseUrl,
            @Value("${server.servlet.context-path:}") String contextPath,
            @Value("${app.short-code.max-collision-retries:10}") int maxRetries) {
        if (maxRetries < 1) {
            throw new IllegalArgumentException("maxRetries must be at least 1");
        }
        this.urlRepository = urlRepository;
        this.generator = generator;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.contextPath = contextPath.endsWith("/") ? contextPath.substring(0, contextPath.length() - 1) : contextPath;
        this.maxRetries = maxRetries;
    }

    public ShortUrlResponse shorten(String longUrl) {
        String normalizedUrl = normalize(longUrl);
        String shortCode = getOrCreateShortCode(normalizedUrl);
        String fullShortUrl = baseUrl + contextPath + "/" + shortCode;
        return new ShortUrlResponse(normalizedUrl, shortCode, fullShortUrl);
    }

    public String getShortCode(String longUrl) {
        String url = normalize(longUrl);
        return getOrCreateShortCode(url);
    }

    @Transactional(readOnly = true)
    public String resolve(String shortCode) {
        Url url = urlRepository.findByShortUrl(shortCode)
                .orElseThrow(() -> new ShortCodeNotFoundException(shortCode));

        if (url.getExpiresAt() != null && url.getExpiresAt().isBefore(LocalDateTime.now(ZoneOffset.UTC))) {
            throw new ShortCodeNotFoundException(shortCode);
        }
        return url.getOriginalUrl();
    }

    @Transactional
    public void recordClick(String shortCode) {
        urlRepository.incrementClickCount(shortCode);
    }

    private String getOrCreateShortCode(String normalizedUrl) {
        Optional<Url> existing = urlRepository.findByOriginalUrl(normalizedUrl);
        if (existing.isPresent()) {
            return existing.get().getShortUrl();
        }
        return createWithCollisionHandling(normalizedUrl);
    }

    private String createWithCollisionHandling(String url) {
        for (int salt = 0; salt < maxRetries; salt++) {
            String code = generator.generate(url, salt);

            Optional<Url> existing = urlRepository.findByShortUrl(code);
            if (existing.isPresent()) {
                if (existing.get().getOriginalUrl().equals(url)) {
                    return existing.get().getShortUrl();
                }
                continue;
            }

            Url urlObj = new Url();
            urlObj.setOriginalUrl(url);
            urlObj.setShortUrl(code);
            urlObj.setClickCount(0L);
            urlObj.setCreatedAt(LocalDateTime.ofInstant(Instant.now(), ZoneOffset.UTC));
            try {
                urlRepository.saveAndFlush(urlObj);
                return urlObj.getShortUrl();
            } catch (DataIntegrityViolationException e) {
                Optional<Url> byUrl = urlRepository.findByOriginalUrl(url);
                if (byUrl.isPresent()) {
                    return byUrl.get().getShortUrl();
                }
                // Otherwise it was a short_url collision — retry with next salt
            }
        }
        throw new IllegalStateException(
                "Failed to generate a unique short code after " + maxRetries + " attempts for: " + url);
    }

    private String normalize(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new IllegalArgumentException("URL must not be blank");
        }
        String trimmed = rawUrl.trim();
        try {
            URI uri = new URI(trimmed);
            if (uri.getScheme() == null) {
                uri = new URI("https://" + trimmed);
            }
            String scheme = uri.getScheme();
            if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) {
                throw new IllegalArgumentException("Only http/https URLs are allowed");
            }
            if (uri.getHost() == null || uri.getHost().isBlank()) {
                throw new IllegalArgumentException("Invalid URL host: " + rawUrl);
            }
            return new URI(
                    scheme.toLowerCase(Locale.ROOT),
                    uri.getUserInfo(),
                    uri.getHost().toLowerCase(Locale.ROOT),
                    uri.getPort(),
                    uri.getPath(),
                    uri.getQuery(),
                    null
            ).toString();
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("Invalid URL: " + rawUrl, e);
        }
    }
}
