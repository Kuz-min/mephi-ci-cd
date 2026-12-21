package org.example.repository;

import java.util.Optional;
import org.example.domain.Link;

/**
 * Репозиторий коротких ссылок.
 */
public interface LinkRepository {
  void save(Link link);

  Optional<Link> findByCode(String code);

  boolean existsByCode(String code);
}
