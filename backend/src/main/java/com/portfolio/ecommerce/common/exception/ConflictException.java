package com.portfolio.ecommerce.common.exception;

/** Violação de regra de negócio ou estado incompatível (e-mail duplicado, estoque insuficiente...). HTTP 409. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
