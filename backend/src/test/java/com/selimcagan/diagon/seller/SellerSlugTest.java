package com.selimcagan.diagon.seller;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Mağaza adından adres parçası (slug) üretimi. */
class SellerSlugTest {

    @Test
    void turkishLettersAreSimplified() {
        assertThat(Seller.slugOf("Koçtaş")).isEqualTo("koctas");
        assertThat(Seller.slugOf("Samsung Türkiye")).isEqualTo("samsung-turkiye");
        assertThat(Seller.slugOf("IŞIK Ağaç Ürünleri")).isEqualTo("isik-agac-urunleri");
        assertThat(Seller.slugOf("İnci Kırtasiye")).isEqualTo("inci-kirtasiye");
    }

    @Test
    void symbolsBecomeSingleDashes() {
        assertThat(Seller.slugOf("  Jack & Jones  ")).isEqualTo("jack-jones");
        assertThat(Seller.slugOf("FLO")).isEqualTo("flo");
        assertThat(Seller.slugOf("Ev'im 2.0!")).isEqualTo("ev-im-2-0");
    }

    @Test
    void storeNameWithoutLettersGetsAddressFromId() {
        Seller seller = new Seller(java.util.UUID.fromString("12345678-0000-0000-0000-000000000000"), "***", null, "05550000000");
        assertThat(seller.getSlug()).isEqualTo("magaza-12345678");
    }
}
