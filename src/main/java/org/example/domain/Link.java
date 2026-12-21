package org.example.domain;

import java.net.URI;
import java.time.Instant;
import java.util.Locale;
import java.util.Set;

/**
 * Доменная модель короткой ссылки.
 */
public final class Link {
  private static final Set<String> ALLOWED_SCHEMES = Set.of("http", "https");

  private final String code;
  private final URI originalUri;
  private final Instant createdAt;
  private final Instant expiresAt;
  private final Integer maxVisits;
  private int visitCount;

  /**
   * Создаёт короткую ссылку и проверяет корректность параметров.
   *
   * @param code код короткой ссылки
   * @param originalUri исходный адрес
   * @param createdAt время создания
   * @param expiresAt время истечения срока действия
   * @param maxVisits максимальное число переходов или {@code null}
   */
  public Link(
      String code, URI originalUri, Instant createdAt, Instant expiresAt, Integer maxVisits) {
    if (originalUri == null) {
      throw new IllegalArgumentException("URL обязателен");
    }

    if (originalUri.getScheme() == null
        || !ALLOWED_SCHEMES.contains(originalUri.getScheme().toLowerCase(Locale.ROOT))) {
      throw new IllegalArgumentException("URL должен использовать схему http или https");
    }

    if (originalUri.getHost() == null || originalUri.getHost().isBlank()) {
      throw new IllegalArgumentException("URL должен содержать хост");
    }

    if (maxVisits != null && maxVisits <= 0) {
      throw new IllegalArgumentException(
          "Количество переходов по ссылке должно быть положительным числом или отсутствовать");
    }

    this.code = code;
    this.originalUri = originalUri;
    this.createdAt = createdAt;
    this.expiresAt = expiresAt;
    this.maxVisits = maxVisits;
    this.visitCount = 0;
  }

  public String getCode() {
    return code;
  }

  public URI getOriginalUri() {
    return originalUri;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getExpiresAt() {
    return expiresAt;
  }

  public Integer getMaxVisits() {
    return maxVisits;
  }

  public synchronized int getVisitCount() {
    return visitCount;
  }

  public boolean isExpired(Instant now) {
    return !now.isBefore(expiresAt);
  }

  public synchronized boolean isLimitReached() {
    return maxVisits != null && visitCount >= maxVisits;
  }

  /**
   * Увеличивает счётчик переходов, только если ссылка ещё доступна.
   *
   * @return {@code true}, если переход разрешён и учтён
   */
  public synchronized boolean tryVisit(Instant now) {
    if (isExpired(now) || isLimitReached()) {
      return false;
    }

    visitCount++;
    return true;
  }
}
