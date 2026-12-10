package com.selimcagan.diagon.identity;

/**
 * Adresin diğer modüllere verilen özeti (sipariş teslimat adresi). Entity dışarı çıkmaz.
 */
public record AddressInfo(
        String recipientName,
        String phone,
        String city,
        String district,
        String addressLine,
        String postalCode) {

    static AddressInfo from(Address address) {
        return new AddressInfo(address.getRecipientName(), address.getPhone(), address.getCity(),
                address.getDistrict(), address.getAddressLine(), address.getPostalCode());
    }
}
