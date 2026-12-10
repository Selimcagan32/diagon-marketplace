package com.selimcagan.diagon.identity;

import java.util.UUID;

/**
 * Identity modülünün dışarıya açtığı adres okuması.
 * Diğer modüller (order) adres tablosuna değil bu arayüze başvurur.
 */
public interface AddressApi {

    /** Kullanıcının kendi adresi; başkasının adresi ya da olmayan adres NotFoundException fırlatır. */
    AddressInfo getOwnedAddress(UUID userId, UUID addressId);
}
