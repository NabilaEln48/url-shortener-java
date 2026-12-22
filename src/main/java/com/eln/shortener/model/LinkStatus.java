package com.eln.shortener.model;

/** Derived state of a short link; never stored, computed from enabled + expiresAt. */
public enum LinkStatus {
    ACTIVE,
    EXPIRED,
    DISABLED
}
