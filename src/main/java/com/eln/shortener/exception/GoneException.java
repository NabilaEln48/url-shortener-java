package com.eln.shortener.exception;

/** The link exists but no longer redirects: expired or disabled (HTTP 410). */
public class GoneException extends RuntimeException {
    public GoneException(String message) {
        super(message);
    }
}
