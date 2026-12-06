package com.argha.url_shortener.dto;

public record UserResponse(
        Long id,
        String username,
        String email
) {}
