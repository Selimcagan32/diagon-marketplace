package com.selimcagan.diagon.cart;

import com.selimcagan.diagon.common.api.ApiResponse;
import com.selimcagan.diagon.common.ratelimit.RateLimit;
import com.selimcagan.diagon.common.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Sepet API'si; misafir de kullanabilir. Token varsa kullanıcının sepeti, yoksa
 * X-Cart-Id başlığındaki misafir sepeti kullanılır. Misafirin ilk eklemesinde sepet kimliği
 * sunucuda üretilir ve cevaptaki "cartId" ile istemciye verilir.
 */
@RestController
@RequestMapping("/api/v1/cart")
public class CartController {

    static final String CART_ID_HEADER = "X-Cart-Id";

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    public ApiResponse<CartResponse> get(@AuthenticationPrincipal Jwt jwt,
                                         @RequestHeader(name = CART_ID_HEADER, required = false) UUID cartId) {
        if (jwt == null && cartId == null) {
            return ApiResponse.ok(CartResponse.empty());
        }
        return ApiResponse.ok(cartService.get(owner(jwt, cartId)));
    }

    /** Her misafir yeni bir sepet açabilir; sınır, Redis'in boş sepetlerle doldurulmasını önler. */
    @RateLimit(name = "cart-add", perMinute = 60)
    @PostMapping("/items")
    public ApiResponse<CartResponse> addItem(@AuthenticationPrincipal Jwt jwt,
                                             @RequestHeader(name = CART_ID_HEADER, required = false) UUID cartId,
                                             @Valid @RequestBody CartItemRequest request) {
        return ApiResponse.ok(cartService.addItem(owner(jwt, cartId), request.variantId(), request.quantity()));
    }

    @PutMapping("/items/{variantId}")
    public ApiResponse<CartResponse> updateItem(@AuthenticationPrincipal Jwt jwt,
                                                @RequestHeader(name = CART_ID_HEADER, required = false) UUID cartId,
                                                @PathVariable UUID variantId,
                                                @Valid @RequestBody CartQuantityRequest request) {
        return ApiResponse.ok(cartService.updateItem(owner(jwt, cartId), variantId, request.quantity()));
    }

    @DeleteMapping("/items/{variantId}")
    public ApiResponse<CartResponse> removeItem(@AuthenticationPrincipal Jwt jwt,
                                                @RequestHeader(name = CART_ID_HEADER, required = false) UUID cartId,
                                                @PathVariable UUID variantId) {
        return ApiResponse.ok(cartService.removeItem(owner(jwt, cartId), variantId));
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clear(@AuthenticationPrincipal Jwt jwt,
                      @RequestHeader(name = CART_ID_HEADER, required = false) UUID cartId) {
        cartService.clear(owner(jwt, cartId));
    }

    /** Girişten hemen sonra çağrılır: misafir sepeti kullanıcı sepetine katılır. Giriş ister. */
    @PostMapping("/merge")
    public ApiResponse<CartResponse> merge(@AuthenticationPrincipal Jwt jwt,
                                           @RequestHeader(CART_ID_HEADER) UUID cartId) {
        return ApiResponse.ok(cartService.merge(CurrentUser.from(jwt).id(), cartId));
    }

    /**
     * Kullanıcı kimliği her zaman token'dan alınır. Misafir başlık göndermediyse yeni sepet kimliği üretilir;
     * tahmin edilemeyen rastgele UUID, başkasının sepetine ulaşılmasını engeller.
     */
    private CartOwner owner(Jwt jwt, UUID cartId) {
        if (jwt != null) {
            return CartOwner.user(CurrentUser.from(jwt).id());
        }
        return CartOwner.guest(cartId != null ? cartId : UUID.randomUUID());
    }
}
