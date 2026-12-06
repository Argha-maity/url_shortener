package com.argha.url_shortener.service;

import com.argha.url_shortener.dto.ShortUrlResponse;
import com.argha.url_shortener.entity.Url;
import com.argha.url_shortener.repository.UrlRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UrlServiceTest {

    @Mock
    private UrlRepository urlRepository;

    private Sha256ShortCodeGenerator generator;
    private UrlService urlService;

    @BeforeEach
    void setUp() {
        generator = new Sha256ShortCodeGenerator(7);
        urlService = new UrlService(urlRepository, generator, "http://localhost:8010", "/api/v1", 3);
    }

    @Test
    void shortenCreatesNewShortUrl() {
        when(urlRepository.findByOriginalUrl("https://example.com/path")).thenReturn(Optional.empty());
        when(urlRepository.findByShortUrl(any())).thenReturn(Optional.empty());
        when(urlRepository.saveAndFlush(any(Url.class))).thenAnswer(inv -> inv.getArgument(0));

        ShortUrlResponse response = urlService.shorten("example.com/path#fragment");

        assertThat(response.originalUrl()).isEqualTo("https://example.com/path");
        assertThat(response.shortCode()).hasSize(7);
        assertThat(response.shortUrl()).isEqualTo("http://localhost:8010/api/v1/" + response.shortCode());
        verify(urlRepository).saveAndFlush(argThat(u -> u.getClickCount() == 0L));
    }

    @Test
    void shortenRetriesOnCollisionAndSucceeds() {
        String normalized = "https://example.com";
        String firstCode = generator.generate(normalized, 0);
        String secondCode = generator.generate(normalized, 1);

        Url collidingUrl = new Url();
        collidingUrl.setOriginalUrl("https://other.com");
        collidingUrl.setShortUrl(firstCode);

        when(urlRepository.findByOriginalUrl(normalized)).thenReturn(Optional.empty());
        when(urlRepository.findByShortUrl(firstCode)).thenReturn(Optional.of(collidingUrl));
        when(urlRepository.findByShortUrl(secondCode)).thenReturn(Optional.empty());
        when(urlRepository.saveAndFlush(any(Url.class))).thenAnswer(inv -> inv.getArgument(0));

        String code = urlService.getShortCode(normalized);

        assertThat(code).isEqualTo(secondCode);
    }

    @Test
    void shortenRetriesOnDataIntegrityViolationRaceCollision() {
        String normalized = "https://example.com";
        String firstCode = generator.generate(normalized, 0);
        String secondCode = generator.generate(normalized, 1);

        when(urlRepository.findByOriginalUrl(normalized)).thenReturn(Optional.empty());
        when(urlRepository.findByShortUrl(any())).thenReturn(Optional.empty());
        when(urlRepository.saveAndFlush(any(Url.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key"))
                .thenAnswer(inv -> inv.getArgument(0));

        String code = urlService.getShortCode(normalized);

        assertThat(code).isEqualTo(secondCode);
    }

    @Test
    void shortenThrowsWhenMaxRetriesExhausted() {
        String normalized = "https://example.com";
        Url collidingUrl = new Url();
        collidingUrl.setOriginalUrl("https://other.com");

        when(urlRepository.findByOriginalUrl(normalized)).thenReturn(Optional.empty());
        when(urlRepository.findByShortUrl(any())).thenReturn(Optional.of(collidingUrl));

        assertThatThrownBy(() -> urlService.getShortCode(normalized))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("after 3 attempts");
    }

    @Test
    void resolveThrowsWhenExpired() {
        Url expired = new Url();
        expired.setOriginalUrl("https://example.com");
        expired.setShortUrl("abc1234");
        expired.setExpiresAt(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(1));

        when(urlRepository.findByShortUrl("abc1234")).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> urlService.resolve("abc1234"))
                .isInstanceOf(ShortCodeNotFoundException.class);
    }

    @Test
    void normalizeRejectsInvalidUrls() {
        assertThatThrownBy(() -> urlService.getShortCode("   "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> urlService.getShortCode("ftp://example.com"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> urlService.getShortCode("http:///only-path"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
