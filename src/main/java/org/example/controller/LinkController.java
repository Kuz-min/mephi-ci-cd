package org.example.controller;

import org.example.service.LinkService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LinkController {
    private final LinkService linkService;
    private final String baseUrl;

    public LinkController(LinkService linkService,
                          @Value("${app.base-url:http://localhost:8080}") String baseUrl) {
        this.linkService = linkService;
        this.baseUrl = baseUrl;
    }

    @PostMapping("/api/links")
    public ResponseEntity<CreateLinkResponse> create(@RequestBody CreateLinkRequest request) {
        var link = linkService.create(request.url(), request.maxVisits());

        var response = new CreateLinkResponse(
                link.getCode(),
                baseUrl + "/" + link.getCode(),
                link.getOriginalUri().toString(),
                link.getExpiresAt(),
                link.getMaxVisits()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{code}")
    public ResponseEntity<Void> redirect(@PathVariable String code) {
        var result = linkService.visit(code);

        return switch (result.status()) {
            case SUCCESS -> ResponseEntity.status(HttpStatus.FOUND)
                    .location(result.redirectUri())
                    .build();
            case NOT_FOUND -> ResponseEntity.notFound().build();
            case UNAVAILABLE -> ResponseEntity.status(HttpStatus.GONE).build();
        };
    }
}
