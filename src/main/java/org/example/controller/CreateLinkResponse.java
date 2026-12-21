package org.example.controller;

import java.time.Instant;

/**
 * Ответ с данными созданной короткой ссылки.
 */
public record CreateLinkResponse(
    String code, String shortUrl, String originalUrl, Instant expiresAt, Integer maxVisits) {}
