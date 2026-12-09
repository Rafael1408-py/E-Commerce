package com.portfolio.ecommerce.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** DTO de entrada para cadastro/atualização de endereço. */
public record AddressRequest(
        @NotBlank(message = "O rótulo é obrigatório")
        @Size(max = 50, message = "O rótulo deve ter no máximo 50 caracteres")
        String label,

        @NotBlank(message = "O logradouro é obrigatório")
        @Size(max = 255, message = "O logradouro deve ter no máximo 255 caracteres")
        String street,

        @NotBlank(message = "O número é obrigatório")
        @Size(max = 20, message = "O número deve ter no máximo 20 caracteres")
        String number,

        @Size(max = 100, message = "O complemento deve ter no máximo 100 caracteres")
        String complement,

        @NotBlank(message = "O bairro é obrigatório")
        @Size(max = 100, message = "O bairro deve ter no máximo 100 caracteres")
        String district,

        @NotBlank(message = "A cidade é obrigatória")
        @Size(max = 100, message = "A cidade deve ter no máximo 100 caracteres")
        String city,

        @NotBlank(message = "O estado é obrigatório")
        @Size(min = 2, max = 2, message = "O estado deve ter 2 caracteres")
        String state,

        @NotBlank(message = "O CEP é obrigatório")
        @Size(max = 20, message = "O CEP deve ter no máximo 20 caracteres")
        String zipCode,

        boolean isDefault
) {
}
