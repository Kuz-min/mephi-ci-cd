package org.example.controller;

import java.time.Instant;

public record CreateLinkResponse(
        String code,
        String shortUrl,
        String originalUrl,
        Instant expiresAt,
        Integer maxVisits
) {
}
