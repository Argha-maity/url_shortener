package com.argha.url_shortener.dto;

public record ShortUrlResponse(
        String originalUrl,
        String shortCode,
        String shortUrl
) {}