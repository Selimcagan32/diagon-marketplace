package com.selimcagan.diagon.common.ratelimit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** İstek sınırı: gerçek Redis sayaçları ve controller'lardaki @RateLimit. */
@SpringBootTest
@AutoConfigureMockMvc
class RateLimitTest {

    /** Belgelerde örnek olarak ayrılmış adresler; başka testlerin sayaçlarıyla karışmaz. */
    private static final String GUEST = "203.0.113.10";
    private static final String OTHER_GUEST = "203.0.113.11";

    @Autowired
    private RateLimiter rateLimiter;

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private MockMvcTester mvc;

    /** Keycloak yerine geçer: başlıktaki token doğrudan kullanıcı kimliği sayılır. */
    @MockitoBean
    private JwtDecoder jwtDecoder;

    private final String key = "test:" + UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();

    @AfterEach
    void cleanUp() {
        redis.delete(List.of("ratelimit:" + key, "ratelimit:order-create:user:" + userId,
                "ratelimit:cart-add:ip:" + GUEST, "ratelimit:cart-add:ip:" + OTHER_GUEST));
    }

    @Test
    void rejectsOverTheLimitAndTellsHowLongToWait() {
        rateLimiter.check(key, 2, Duration.ofSeconds(30));
        rateLimiter.check(key, 2, Duration.ofSeconds(30));

        assertThatThrownBy(() -> rateLimiter.check(key, 2, Duration.ofSeconds(30)))
                .isInstanceOfSatisfying(TooManyRequestsException.class,
                        ex -> assertThat(ex.retryAfterSeconds()).isBetween(1L, 30L));
    }

    @Test
    void acceptsAgainWhenTheWindowEnds() throws Exception {
        rateLimiter.check(key, 1, Duration.ofMillis(200));
        Thread.sleep(400);

        assertThatCode(() -> rateLimiter.check(key, 1, Duration.ofMillis(200))).doesNotThrowAnyException();
    }

    @Test
    void requestIsAcceptedWhenRedisIsDown() {
        StringRedisTemplate broken = mock(StringRedisTemplate.class);
        when(broken.execute(any(RedisScript.class), anyList(), any(), any()))
                .thenThrow(new RedisConnectionFailureException("kapalı"));

        assertThatCode(() -> new RateLimiter(broken).check(key, 1, Duration.ofSeconds(1)))
                .doesNotThrowAnyException();
    }

    @Test
    void orderCreationIsLimitedPerUser() {
        // Sepet boş olduğu için sipariş oluşmaz (409); istek yine de sayılır.
        for (int i = 0; i < 10; i++) {
            assertThat(createOrder(userId)).hasStatus(409);
        }

        MvcTestResult rejected = createOrder(userId);
        assertThat(rejected).hasStatus(429).containsHeader("Retry-After")
                .bodyJson().extractingPath("$.error.code").isEqualTo("TOO_MANY_REQUESTS");
        UUID otherUser = UUID.randomUUID();
        assertThat(createOrder(otherUser)).hasStatus(409);
        redis.delete("ratelimit:order-create:user:" + otherUser);
    }

    @Test
    void guestCartIsLimitedPerIpAddress() {
        for (int i = 0; i < 60; i++) {
            assertThat(addToCart(GUEST)).hasStatus(404);
        }

        assertThat(addToCart(GUEST)).hasStatus(429);
        assertThat(addToCart(OTHER_GUEST)).hasStatus(404);
    }

    private MvcTestResult createOrder(UUID user) {
        when(jwtDecoder.decode(user.toString())).thenReturn(Jwt.withTokenValue(user.toString())
                .header("alg", "none").subject(user.toString()).build());
        return mvc.post().uri("/api/v1/orders")
                .header("Authorization", "Bearer " + user)
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"addressId\":\"" + UUID.randomUUID() + "\"}")
                .exchange();
    }

    /** Olmayan bir varyant; sepet açılmaz (404) ama istek sayılır. */
    private MvcTestResult addToCart(String ip) {
        return mvc.post().uri("/api/v1/cart/items")
                .with(request -> {
                    request.setRemoteAddr(ip);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"variantId\":\"" + UUID.randomUUID() + "\",\"quantity\":1}")
                .exchange();
    }
}
