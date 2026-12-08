package com.portfolio.ecommerce.common.exception;

/** Recurso inexistente (ou que o usuário não pode ver). Resulta em HTTP 404. */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
