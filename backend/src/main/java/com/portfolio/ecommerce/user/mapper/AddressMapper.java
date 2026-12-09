package com.portfolio.ecommerce.user.mapper;

import com.portfolio.ecommerce.user.dto.AddressRequest;
import com.portfolio.ecommerce.user.dto.AddressResponse;
import com.portfolio.ecommerce.user.entity.Address;
import org.springframework.stereotype.Component;

/** Conversor manual entre entidade Address e seus DTOs (sem MapStruct/processador de anotações). */
@Component
public class AddressMapper {

    public Address toEntity(AddressRequest request) {
        var address = new Address();
        address.setLabel(request.label());
        address.setStreet(request.street());
        address.setNumber(request.number());
        address.setComplement(request.complement());
        address.setDistrict(request.district());
        address.setCity(request.city());
        address.setState(request.state());
        address.setZipCode(request.zipCode());
        address.setDefault(request.isDefault());
        return address;
    }

    public AddressResponse toResponse(Address address) {
        return new AddressResponse(
                address.getId(),
                address.getLabel(),
                address.getStreet(),
                address.getNumber(),
                address.getComplement(),
                address.getDistrict(),
                address.getCity(),
                address.getState(),
                address.getZipCode(),
                address.isDefault(),
                address.getCreatedAt(),
                address.getUpdatedAt());
    }
}
