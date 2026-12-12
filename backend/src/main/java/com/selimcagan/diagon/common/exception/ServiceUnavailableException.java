package com.selimcagan.diagon.common.exception;

/**
 * Bağlı olunan bir servise (örneğin OpenSearch) ulaşılamadığında fırlatılır.
 * HTTP 503 olarak döner; istemci bir süre sonra tekrar deneyebilir.
 */
public class ServiceUnavailableException extends RuntimeException {

    private final String code;

    public ServiceUnavailableException(String code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
