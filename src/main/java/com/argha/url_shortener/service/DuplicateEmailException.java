package com.argha.url_shortener.service;

public class DuplicateEmailException extends RuntimeException {
    public DuplicateEmailException(String email) {
        super("An account with email already exists: " + email);
    }
}
