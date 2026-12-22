package com.selimcagan.diagon.common.ratelimit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

/**
 * İstek sayacı (sabit pencere): ilk istek sayacı açar, sayaç pencere sonunda kendiliğinden silinir.
 * Sayaçlar Redis'tedir; backend birden fazla kopya çalışsa da sınır toplam istek için geçerlidir.
 */
@Component
public class RateLimiter {

    private static final Logger log = LoggerFactory.getLogger(RateLimiter.class);

    /**
     * Artırma ve süre verme tek adımda yapılır. Ayrı komutlar olsaydı ikisinin arasında çöken bir kopya
     * süresiz bir sayaç bırakır ve kullanıcı kalıcı olarak engellenirdi.
     * Sınır aşılmadıysa 0, aşıldıysa pencerenin bitmesine kalan milisaniye döner.
     */
    private static final RedisScript<Long> COUNT = new DefaultRedisScript<>("""
            local count = redis.call('INCR', KEYS[1])
            if count == 1 then redis.call('PEXPIRE', KEYS[1], ARGV[2]) end
            if count <= tonumber(ARGV[1]) then return 0 end
            return math.max(redis.call('PTTL', KEYS[1]), 1)
            """, Long.class);

    private final StringRedisTemplate redis;

    public RateLimiter(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /**
     * İsteği sayar; sınır aşıldıysa TooManyRequestsException fırlatır.
     * Redis'e ulaşılamazsa istek kabul edilir: sayaç çökünce site çökmez.
     */
    public void check(String key, int limit, Duration window) {
        Long waitMillis;
        try {
            waitMillis = redis.execute(COUNT, List.of("ratelimit:" + key),
                    Integer.toString(limit), Long.toString(window.toMillis()));
        } catch (DataAccessException ex) {
            log.warn("İstek sayılamadı, sınır uygulanmıyor", ex);
            return;
        }
        if (waitMillis != null && waitMillis > 0) {
            throw new TooManyRequestsException(Duration.ofMillis(waitMillis));
        }
    }
}
