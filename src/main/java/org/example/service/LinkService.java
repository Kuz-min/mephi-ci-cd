package org.example.service;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Duration;
import java.time.Instant;
import org.example.domain.CodeGenerator;
import org.example.domain.Link;
import org.example.repository.LinkRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Сервис создания коротких ссылок и переходов по ним.
 */
@Service
public class LinkService {
  private final LinkRepository linkRepository;
  private final CodeGenerator codeGenerator;
  private final Duration expirationDelay;

  /**
   * Создаёт сервис.
   *
   * @param linkRepository репозиторий ссылок
   * @param codeGenerator генератор кодов
   * @param expirationDelay срок действия ссылки
   */
  public LinkService(
      LinkRepository linkRepository,
      CodeGenerator codeGenerator,
      @Value("${LINK_EXPIRATION_DELAY:PT24H}") Duration expirationDelay) {
    this.linkRepository = linkRepository;
    this.codeGenerator = codeGenerator;
    this.expirationDelay = expirationDelay;
  }

  /**
   * Создаёт новую короткую ссылку.
   *
   * @param url исходный URL
   * @param maxVisits максимальное число переходов или {@code null}
   * @return созданная ссылка
   */
  public Link create(String url, Integer maxVisits) {
    if (url == null || url.isBlank()) {
      throw new IllegalArgumentException("URL обязателен");
    }

    URI originalUri;
    try {
      originalUri = new URI(url);
    } catch (URISyntaxException exception) {
      throw new IllegalArgumentException("Некорректный URL: " + url, exception);
    }

    String code;
    do {
      code = codeGenerator.next();
    } while (linkRepository.existsByCode(code));

    var now = Instant.now();
    var link = new Link(code, originalUri, now, now.plus(expirationDelay), maxVisits);
    linkRepository.save(link);
    return link;
  }

  /**
   * Обрабатывает переход по короткой ссылке.
   *
   * @param code код короткой ссылки
   * @return результат перехода
   */
  public VisitResult visit(String code) {
    var link = linkRepository.findByCode(code).orElse(null);

    if (link == null) {
      return new VisitResult(VisitStatus.NOT_FOUND, null);
    }

    if (!link.tryVisit(Instant.now())) {
      return new VisitResult(VisitStatus.UNAVAILABLE, null);
    }

    return new VisitResult(VisitStatus.SUCCESS, link.getOriginalUri());
  }

  /**
   * Результат перехода по короткой ссылке.
   *
   * @param status статус перехода
   * @param redirectUri адрес перенаправления
   */
  public record VisitResult(VisitStatus status, URI redirectUri) {}

  /**
   * Статус перехода по короткой ссылке.
   */
  public enum VisitStatus {
    SUCCESS,
    NOT_FOUND,
    UNAVAILABLE
  }
}
