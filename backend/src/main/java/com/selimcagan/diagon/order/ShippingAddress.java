package com.selimcagan.diagon.order;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * Siparişe kopyalanan teslimat adresi. Ayrı tablo değildir; orders tablosunun ship_* sütunlarında durur.
 * Müşteri adresini sonradan değiştirse de siparişteki adres değişmez.
 */
@Embeddable
public class ShippingAddress {

    @Column(name = "ship_recipient_name", nullable = false, updatable = false, length = 100)
    private String recipientName;

    @Column(name = "ship_phone", nullable = false, updatable = false, length = 20)
    private String phone;

    @Column(name = "ship_city", nullable = false, updatable = false, length = 50)
    private String city;

    @Column(name = "ship_district", nullable = false, updatable = false, length = 50)
    private String district;

    @Column(name = "ship_address_line", nullable = false, updatable = false)
    private String addressLine;

    @Column(name = "ship_postal_code", updatable = false, length = 10)
    private String postalCode;

    /** JPA'nın veritabanından okurken kullandığı boş constructor. */
    protected ShippingAddress() {
    }

    public ShippingAddress(String recipientName, String phone, String city, String district,
                           String addressLine, String postalCode) {
        this.recipientName = recipientName;
        this.phone = phone;
        this.city = city;
        this.district = district;
        this.addressLine = addressLine;
        this.postalCode = postalCode;
    }

    public String getRecipientName() {
        return recipientName;
    }

    public String getPhone() {
        return phone;
    }

    public String getCity() {
        return city;
    }

    public String getDistrict() {
        return district;
    }

    public String getAddressLine() {
        return addressLine;
    }

    public String getPostalCode() {
        return postalCode;
    }
}
