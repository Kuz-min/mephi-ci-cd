package org.example.controller;

/**
 * Запрос на создание короткой ссылки.
 */
public record CreateLinkRequest(String url, Integer maxVisits) {}
