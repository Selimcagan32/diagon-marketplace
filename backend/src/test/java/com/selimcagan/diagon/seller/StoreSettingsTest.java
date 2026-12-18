package com.selimcagan.diagon.seller;

import com.selimcagan.diagon.common.exception.NotFoundException;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Satıcının mağaza ayarları: açıklama, şehir ve logo. Örnek veri Samsung Türkiye mağazası (V25, V26). */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class StoreSettingsTest {

    @Autowired
    private SellerService sellerService;

    @Autowired
    private SellerRepository sellerRepository;

    @Autowired
    private Validator validator;

    @Autowired
    private MockMvcTester mvc;

    @Test
    void sellerUpdatesOwnStoreAndPublicPageShowsIt() {
        UUID samsung = sellerRepository.findBySlugAndStatus("samsung-turkiye", SellerStatus.APPROVED).orElseThrow().getId();

        StoreResponse updated = sellerService.updateOwnStore(samsung,
                new StoreSettingsRequest("  Yeni açıklama  ", "İzmir", "/images/stores/samsung.webp"));

        assertThat(updated.description()).isEqualTo("Yeni açıklama");
        assertThat(updated.city()).isEqualTo("İzmir");
        // Ad ve adres değişmez; eski bağlantılar çalışmaya devam eder.
        assertThat(updated.slug()).isEqualTo("samsung-turkiye");
        sellerRepository.flush();
        var body = assertThat(mvc.get().uri("/api/v1/stores/samsung-turkiye")).hasStatusOk().bodyJson();
        body.extractingPath("$.data.logoUrl").isEqualTo("/images/stores/samsung.webp");
        body.extractingPath("$.data.city").isEqualTo("İzmir");
    }

    @Test
    void blankFieldsClearTheValue() {
        UUID samsung = sellerRepository.findBySlugAndStatus("samsung-turkiye", SellerStatus.APPROVED).orElseThrow().getId();

        StoreResponse updated = sellerService.updateOwnStore(samsung, new StoreSettingsRequest(" ", "", null));

        assertThat(updated.description()).isNull();
        assertThat(updated.city()).isNull();
        assertThat(updated.logoUrl()).isNull();
    }

    @Test
    void pendingApplicantHasNoStoreToEdit() {
        UUID pending = sellerRepository.saveAndFlush(
                new Seller(UUID.randomUUID(), "Bekleyen Dükkan", null, "05550000000")).getId();

        assertThatThrownBy(() -> sellerService.getOwnStore(pending)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void logoMustBeSitePathOrHttpsAddress() {
        assertThat(validator.validate(new StoreSettingsRequest(null, null, "/images/stores/a.webp"))).isEmpty();
        assertThat(validator.validate(new StoreSettingsRequest(null, null, "https://cdn.example.com/a.png"))).isEmpty();
        assertThat(validator.validate(new StoreSettingsRequest(null, null, "http://example.com/a.png"))).hasSize(1);
        assertThat(validator.validate(new StoreSettingsRequest(null, null, "javascript:alert(1)"))).hasSize(1);
    }

    @Test
    void settingsNeedSignIn() {
        assertThat(mvc.get().uri("/api/v1/seller/store")).hasStatus(401);
    }
}
