package com.portfolio.ecommerce.common.exception;

/** Requisição inválida que não é coberta pela validação de campos (ex.: upload de arquivo inválido). HTTP 400. */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
