package com.portfolio.ecommerce.order.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.util.Objects;

/**
 * Snapshot do endereço de entrega no momento do checkout. Guardar os campos (em vez de referenciar
 * a tabela addresses) garante que editar ou excluir o endereço depois não altere o histórico.
 */
@Embeddable
public class ShippingAddress {

    @Column(name = "ship_label", nullable = false, length = 50)
    private String label;

    @Column(name = "ship_street", nullable = false, length = 255)
    private String street;

    @Column(name = "ship_number", nullable = false, length = 20)
    private String number;

    @Column(name = "ship_complement", length = 100)
    private String complement;

    @Column(name = "ship_district", nullable = false, length = 100)
    private String district;

    @Column(name = "ship_city", nullable = false, length = 100)
    private String city;

    @Column(name = "ship_state", nullable = false, length = 2)
    private String state;

    @Column(name = "ship_zip_code", nullable = false, length = 20)
    private String zipCode;

    protected ShippingAddress() {
    }

    public ShippingAddress(String label, String street, String number, String complement,
                           String district, String city, String state, String zipCode) {
        this.label = label;
        this.street = street;
        this.number = number;
        this.complement = complement;
        this.district = district;
        this.city = city;
        this.state = state;
        this.zipCode = zipCode;
    }

    public String getLabel() {
        return label;
    }

    public String getStreet() {
        return street;
    }

    public String getNumber() {
        return number;
    }

    public String getComplement() {
        return complement;
    }

    public String getDistrict() {
        return district;
    }

    public String getCity() {
        return city;
    }

    public String getState() {
        return state;
    }

    public String getZipCode() {
        return zipCode;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ShippingAddress that)) return false;
        return Objects.equals(label, that.label)
                && Objects.equals(street, that.street)
                && Objects.equals(number, that.number)
                && Objects.equals(complement, that.complement)
                && Objects.equals(district, that.district)
                && Objects.equals(city, that.city)
                && Objects.equals(state, that.state)
                && Objects.equals(zipCode, that.zipCode);
    }

    @Override
    public int hashCode() {
        return Objects.hash(label, street, number, complement, district, city, state, zipCode);
    }
}
