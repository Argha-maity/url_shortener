package com.argha.url_shortener.util;

import java.math.BigInteger;
import java.util.Objects;

public final class Base62Encoder {

    private static final String ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
    private static final BigInteger BASE = BigInteger.valueOf(62);

    private Base62Encoder() {}

    public static String encode(byte[] bytes) {
        Objects.requireNonNull(bytes, "bytes must not be null");
        BigInteger value = new BigInteger(1, bytes);
        if (value.signum() == 0) {
            return String.valueOf(ALPHABET.charAt(0));
        }
        StringBuilder sb = new StringBuilder();
        while (value.compareTo(BigInteger.ZERO) > 0) {
            BigInteger[] qr = value.divideAndRemainder(BASE);
            sb.append(ALPHABET.charAt(qr[1].intValue()));
            value = qr[0];
        }
        return sb.reverse().toString();
    }
}