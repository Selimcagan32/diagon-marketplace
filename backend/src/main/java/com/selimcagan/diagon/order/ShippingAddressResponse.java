package com.selimcagan.diagon.order;

public record ShippingAddressResponse(
        String recipientName,
        String phone,
        String city,
        String district,
        String addressLine,
        String postalCode) {

    static ShippingAddressResponse from(ShippingAddress address) {
        return new ShippingAddressResponse(address.getRecipientName(), address.getPhone(), address.getCity(),
                address.getDistrict(), address.getAddressLine(), address.getPostalCode());
    }
}
