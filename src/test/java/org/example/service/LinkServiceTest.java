package org.example.service;

import org.example.domain.CodeGenerator;
import org.example.domain.Link;
import org.example.repository.LinkRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LinkServiceTest {
    private static final Duration EXPIRATION_DELAY = Duration.ofHours(24);
    private static final String CODE = "abc123";
    private static final URI ORIGINAL_URI = URI.create("https://example.com");

    @Mock
    private LinkRepository linkRepository;

    @Mock
    private CodeGenerator codeGenerator;

    private LinkService linkService;

    @BeforeEach
    void setUp() {
        linkService = new LinkService(linkRepository, codeGenerator, EXPIRATION_DELAY);
    }

    @Nested
    class Create {
        @Test
        void createsAndSavesLinkWithGeneratedCode() {
            when(codeGenerator.next()).thenReturn(CODE);

            var before = Instant.now();
            var link = linkService.create("https://example.com/path", 5);
            var after = Instant.now();

            assertThat(link.getCode()).isEqualTo(CODE);
            assertThat(link.getOriginalUri()).isEqualTo(URI.create("https://example.com/path"));
            assertThat(link.getMaxVisits()).isEqualTo(5);
            assertThat(link.getVisitCount()).isZero();
            assertThat(link.getCreatedAt()).isBetween(before, after);
            assertThat(link.getExpiresAt()).isBetween(
                    before.plus(EXPIRATION_DELAY),
                    after.plus(EXPIRATION_DELAY));

            verify(linkRepository).existsByCode(CODE);
            verify(linkRepository).save(link);
        }

        @Test
        void allowsMissingMaxVisits() {
            when(codeGenerator.next()).thenReturn(CODE);

            var link = linkService.create("https://example.com", null);

            assertThat(link.getMaxVisits()).isNull();
            verify(linkRepository).save(link);
        }

        @Test
        void retriesWhenGeneratedCodeAlreadyExists() {
            when(codeGenerator.next()).thenReturn("taken", "free");
            when(linkRepository.existsByCode("taken")).thenReturn(true);

            var link = linkService.create("https://example.com", null);

            assertThat(link.getCode()).isEqualTo("free");
            verify(codeGenerator, times(2)).next();
            verify(linkRepository).save(link);
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {"   "})
        void rejectsMissingUrl(String url) {
            assertThatThrownBy(() -> linkService.create(url, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("URL");

            verifyNoInteractions(codeGenerator, linkRepository);
        }

        @ParameterizedTest
        @ValueSource(strings = {"not a url", "http://exa mple.com", "https://example.com/%zz"})
        void rejectsMalformedUrl(String url) {
            assertThatThrownBy(() -> linkService.create(url, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Некорректный URL");

            verifyNoInteractions(codeGenerator, linkRepository);
        }

        @ParameterizedTest
        @ValueSource(strings = {"ftp://example.com", "example.com"})
        void rejectsUrlWithoutHttpOrHttpsScheme(String url) {
            when(codeGenerator.next()).thenReturn(CODE);

            assertThatThrownBy(() -> linkService.create(url, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("http или https");

            verify(linkRepository, never()).save(any());
        }

        @Test
        void rejectsUrlWithoutHost() {
            when(codeGenerator.next()).thenReturn(CODE);

            assertThatThrownBy(() -> linkService.create("http:///path", null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("хост");

            verify(linkRepository, never()).save(any());
        }

        @ParameterizedTest
        @ValueSource(ints = {0, -1, -100})
        void rejectsNonPositiveMaxVisits(int maxVisits) {
            when(codeGenerator.next()).thenReturn(CODE);

            assertThatThrownBy(() -> linkService.create("https://example.com", maxVisits))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Количество переходов");

            verify(linkRepository, never()).save(any());
        }
    }

    @Nested
    class Visit {
        @Test
        void returnsNotFoundForUnknownCode() {
            when(linkRepository.findByCode("missing")).thenReturn(Optional.empty());

            var result = linkService.visit("missing");

            assertThat(result.status()).isEqualTo(LinkService.VisitStatus.NOT_FOUND);
            assertThat(result.redirectUri()).isNull();
        }

        @Test
        void redirectsAndIncrementsVisitCount() {
            var link = activeLink(null);
            when(linkRepository.findByCode(CODE)).thenReturn(Optional.of(link));

            var result = linkService.visit(CODE);

            assertThat(result.status()).isEqualTo(LinkService.VisitStatus.SUCCESS);
            assertThat(result.redirectUri()).isEqualTo(ORIGINAL_URI);
            assertThat(link.getVisitCount()).isEqualTo(1);
        }

        @Test
        void stopsAtMaxVisitsWithoutIncrementingVisitCount() {
            var link = activeLink(1);
            when(linkRepository.findByCode(CODE)).thenReturn(Optional.of(link));

            assertThat(linkService.visit(CODE).status()).isEqualTo(LinkService.VisitStatus.SUCCESS);
            assertThat(linkService.visit(CODE).status()).isEqualTo(LinkService.VisitStatus.UNAVAILABLE);
            assertThat(link.getVisitCount()).isEqualTo(1);
        }

        @Test
        void returnsUnavailableForExpiredLinkWithoutIncrementingVisitCount() {
            var now = Instant.now();
            var expired = new Link(
                    CODE,
                    ORIGINAL_URI,
                    now.minus(Duration.ofHours(2)),
                    now.minus(Duration.ofHours(1)),
                    null);
            when(linkRepository.findByCode(CODE)).thenReturn(Optional.of(expired));

            var result = linkService.visit(CODE);

            assertThat(result.status()).isEqualTo(LinkService.VisitStatus.UNAVAILABLE);
            assertThat(result.redirectUri()).isNull();
            assertThat(expired.getVisitCount()).isZero();
        }
    }

    private Link activeLink(Integer maxVisits) {
        var now = Instant.now();
        return new Link(CODE, ORIGINAL_URI, now, now.plus(Duration.ofHours(1)), maxVisits);
    }
}
