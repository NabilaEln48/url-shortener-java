package com.eln.shortener.service;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Set;
import java.util.regex.Pattern;

/** Generates short codes and owns the custom-alias rules. */
@Component
public class Base62CodeGenerator {

    static final String ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
    static final int DEFAULT_LENGTH = 7;

    /** Custom aliases: 3-32 chars of letters, digits, dash, underscore. */
    public static final Pattern ALIAS_PATTERN = Pattern.compile("^[A-Za-z0-9_-]{3,32}$");

    /** Codes that would collide with the API's own routes. */
    private static final Set<String> RESERVED = Set.of("api", "stats", "links", "error", "favicon.ico");

    private final SecureRandom random = new SecureRandom();

    public String generate() {
        return generate(DEFAULT_LENGTH);
    }

    public String generate(int length) {
        StringBuilder code = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return code.toString();
    }

    public static boolean isValidAlias(String alias) {
        return alias != null && ALIAS_PATTERN.matcher(alias).matches();
    }

    public static boolean isReserved(String alias) {
        return alias != null && RESERVED.contains(alias.toLowerCase());
    }
}
