package org.example.repository;

import org.example.domain.Link;

import java.util.Optional;

public interface LinkRepository {
    void save(Link link);

    Optional<Link> findByCode(String code);

    boolean existsByCode(String code);
}
