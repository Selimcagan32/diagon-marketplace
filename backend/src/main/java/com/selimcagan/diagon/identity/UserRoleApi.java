package com.selimcagan.diagon.identity;

import java.util.UUID;

/**
 * Identity modülünün dışarıya açtığı rol işlemleri.
 * Diğer modüller (örneğin seller) Keycloak'ı bilmeden bu arayüzü çağırır.
 */
public interface UserRoleApi {

    /** Kullanıcıya bir realm rolü atar (örneğin "seller"). Rol zaten varsa bir şey değişmez. */
    void assignRealmRole(UUID userId, String roleName);
}
