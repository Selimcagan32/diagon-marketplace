// Keycloak'ın oturum kontrolü sonucunu ana sayfaya iletir. Ayrı dosyada durur, çünkü sitenin
// güvenlik kuralı (Content-Security-Policy) HTML içine yazılmış betikleri çalıştırmaz.
parent.postMessage(location.href, location.origin)
