package com.argha.url_shortener.controller;

import com.argha.url_shortener.dto.ShortUrlResponse;
import com.argha.url_shortener.dto.ShortenRequest;
import com.argha.url_shortener.service.UrlService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping("")
public class UrlController {
    private final UrlService urlService;

    public UrlController(UrlService urlService) {
        this.urlService = urlService;
    }

    @PostMapping("/longUrl")
    public ResponseEntity<ShortUrlResponse> generateShortUrl(@Valid @RequestBody ShortenRequest request) {
        ShortUrlResponse response = urlService.shorten(request.url());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{shortCode}")
    public ResponseEntity<Void> redirectShortUrl(@PathVariable String shortCode) {
        if (shortCode == null || shortCode.isBlank()) {
            return ResponseEntity.badRequest().build();
        }

        String original = urlService.resolve(shortCode);
        urlService.recordClick(shortCode);
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(original)).build();
    }
}
