package com.example.backend.config;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

public final class Horaires {
    public static final ZoneId PARIS = ZoneId.of("Europe/Paris");

    private Horaires() {
    }

    public static LocalDateTime maintenantParis() {
        return LocalDateTime.now(PARIS);
    }

    public static Instant instantUtc(LocalDateTime dateUtc) {
        return dateUtc == null ? null : dateUtc.toInstant(ZoneOffset.UTC);
    }
}
