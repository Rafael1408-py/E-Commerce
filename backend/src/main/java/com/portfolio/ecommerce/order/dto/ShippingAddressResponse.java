package com.portfolio.ecommerce.order.dto;

/** Snapshot do endereço de entrega gravado no pedido. */
public record ShippingAddressResponse(
        String label,
        String street,
        String number,
        String complement,
        String district,
        String city,
        String state,
        String zipCode
) {
}
