package com.argha.url_shortener.service;

import com.argha.url_shortener.util.Base62Encoder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * SHA-256 based short code generator.
 *
 * Strategy:
 *   1. Compute SHA-256 of (url + optional "#salt").
 *   2. Encode the 32-byte digest as Base62 (~43 chars).
 *   3. Take the first N chars (default 7) as the short code.
 *
 * Because we truncate, collisions WILL happen at scale.
 * The service layer handles them by retrying with an incrementing salt.
 */
@Component
public class Sha256ShortCodeGenerator {

    private final int codeLength;

    public Sha256ShortCodeGenerator(@Value("${app.short-code.length:7}") int codeLength) {
        if (codeLength < 1 || codeLength > 20) {
            throw new IllegalArgumentException("codeLength must be between 1 and 20");
        }
        this.codeLength = codeLength;
    }

    /**
     * @param url    canonical URL
     * @param salt   0 = no salt (first attempt), >0 = collision retry
     */
    public String generate(String url, int salt) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            String input = (salt == 0) ? url : url + "#" + salt;
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));

            String encoded = Base62Encoder.encode(hash);

            // Safety: pad if encoding is somehow shorter than codeLength
            if (encoded.length() < codeLength) {
                encoded = "0".repeat(codeLength - encoded.length()) + encoded;
            }
            return encoded.substring(0, codeLength);

        } catch (NoSuchAlgorithmException e) {
            // SHA-256 is guaranteed by the JLS - this should never happen
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}