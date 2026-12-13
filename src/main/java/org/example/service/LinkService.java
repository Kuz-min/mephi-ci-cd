package org.example.service;

import org.example.domain.CodeGenerator;
import org.example.domain.Link;
import org.example.repository.LinkRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Duration;
import java.time.Instant;

@Service
public class LinkService {
    private final LinkRepository linkRepository;
    private final CodeGenerator codeGenerator;
    private final Duration expirationDelay;

    public LinkService(LinkRepository linkRepository,
                       CodeGenerator codeGenerator,
                       @Value("${LINK_EXPIRATION_DELAY:PT24H}") Duration expirationDelay) {
        this.linkRepository = linkRepository;
        this.codeGenerator = codeGenerator;
        this.expirationDelay = expirationDelay;
    }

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

    public record VisitResult(VisitStatus status, URI redirectUri) {
    }

    public enum VisitStatus {
        SUCCESS,
        NOT_FOUND,
        UNAVAILABLE
    }
}
