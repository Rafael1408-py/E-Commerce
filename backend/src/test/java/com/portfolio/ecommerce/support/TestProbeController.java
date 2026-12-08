package com.portfolio.ecommerce.support;

import com.portfolio.ecommerce.common.exception.ConflictException;
import com.portfolio.ecommerce.common.exception.ResourceNotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Endpoints que existem só nos testes, para provocar cada tipo de erro e exercitar a segurança. */
@RestController
@RequestMapping("/api/test")
public class TestProbeController {

    public record ProbeRequest(@NotBlank String name) {
    }

    @GetMapping("/ping")
    public String ping() {
        return "pong";
    }

    @PostMapping("/validation")
    public void validation(@Valid @RequestBody ProbeRequest request) {
    }

    @GetMapping("/not-found")
    public void notFound() {
        throw new ResourceNotFoundException("Produto 42 não existe");
    }

    @GetMapping("/conflict")
    public void conflict() {
        throw new ConflictException("Estoque insuficiente");
    }

    @GetMapping("/forbidden")
    public void forbidden() {
        throw new AccessDeniedException("negado");
    }

    @GetMapping("/boom")
    public void boom() {
        throw new IllegalStateException("detalhe interno que não pode vazar");
    }
}
