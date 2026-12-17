package com.selimcagan.diagon.seller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Herkese açık mağaza sayfası: giriş gerekmez, sadece onaylanmış mağaza görünür, telefon dönmez.
 * Seed mağazası V25 ve V26'dan gelir.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class StoreControllerTest {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private SellerRepository sellerRepository;

    @Test
    void approvedStoreIsPublicWithoutPhone() {
        var body = assertThat(mvc.get().uri("/api/v1/stores/samsung-turkiye")).hasStatusOk().bodyJson();
        body.extractingPath("$.data.storeName").isEqualTo("Samsung Türkiye");
        body.extractingPath("$.data.official").isEqualTo(true);
        body.extractingPath("$.data.city").isEqualTo("İstanbul");
        body.doesNotHavePath("$.data.phone");
    }

    @Test
    void officialStoreListHasOnlyApprovedOfficialStores() {
        sellerRepository.saveAndFlush(new Seller(UUID.randomUUID(), "Bekleyen Dükkan", null, "05550000000"));

        var body = assertThat(mvc.get().uri("/api/v1/stores?official=true")).hasStatusOk().bodyJson();
        body.extractingPath("$.data[*].official").asArray().isNotEmpty().containsOnly(true);
        body.extractingPath("$.data[*].storeName").asArray().contains("Samsung Türkiye").doesNotContain("Bekleyen Dükkan");
        body.doesNotHavePath("$.data[0].phone");
    }

    @Test
    void pendingApplicationHasNoStorePage() {
        sellerRepository.saveAndFlush(new Seller(UUID.randomUUID(), "Bekleyen Dükkan", null, "05550000000"));

        assertThat(mvc.get().uri("/api/v1/stores/bekleyen-dukkan")).hasStatus(404);
    }

    @Test
    void unknownStoreIsNotFound() {
        assertThat(mvc.get().uri("/api/v1/stores/olmayan-magaza")).hasStatus(404);
    }
}
