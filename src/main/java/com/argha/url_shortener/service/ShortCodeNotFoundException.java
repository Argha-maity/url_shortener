package com.argha.url_shortener.service;

public class ShortCodeNotFoundException extends RuntimeException{
    public ShortCodeNotFoundException(String code) {
        super("Short code not found: " + code);
    }
}
