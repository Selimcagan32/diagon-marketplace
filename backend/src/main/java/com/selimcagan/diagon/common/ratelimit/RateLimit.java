package com.selimcagan.diagon.common.ratelimit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Controller metoduna istek sınırı koyar. Giriş yapmış kullanıcı kendi kimliğiyle, misafir IP adresiyle
 * sayılır; sınır aşılınca metot çalışmaz ve 429 döner.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RateLimit {

    /** Sayacın adı; aynı adı taşıyan metotlar aynı sayacı paylaşır. */
    String name();

    /** Bir dakikada en fazla kaç istek kabul edilir. */
    int perMinute();
}
