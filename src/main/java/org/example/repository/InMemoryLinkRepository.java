package org.example.repository;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.example.domain.Link;
import org.springframework.stereotype.Repository;

/**
 * Хранилище коротких ссылок в памяти.
 */
@Repository
public class InMemoryLinkRepository implements LinkRepository {
  private final ConcurrentHashMap<String, Link> links = new ConcurrentHashMap<>();

  @Override
  public void save(Link link) {
    links.put(link.getCode(), link);
  }

  @Override
  public Optional<Link> findByCode(String code) {
    return Optional.ofNullable(links.get(code));
  }

  @Override
  public boolean existsByCode(String code) {
    return links.containsKey(code);
  }
}
