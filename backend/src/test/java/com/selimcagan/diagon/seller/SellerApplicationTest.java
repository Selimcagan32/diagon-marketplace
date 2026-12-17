package com.selimcagan.diagon.seller;

import com.selimcagan.diagon.common.security.CurrentUser;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Başvuru, başvuranın token'daki adını ve e-postasını saklar; admin bunları listede görür. */
@SpringBootTest
@Transactional
class SellerApplicationTest {

    @Autowired
    private SellerService sellerService;

    @Test
    void applicationKeepsApplicantNameAndEmail() {
        CurrentUser user = new CurrentUser(UUID.randomUUID(), "ayse@ornek.com", "Ayşe", "Yılmaz", List.of("customer"));

        sellerService.apply(user, new SellerApplicationRequest("Ayşe Seramik", "El yapımı", "05551112233"));

        SellerResponse pending = sellerService.listByStatus(SellerStatus.PENDING).stream()
                .filter(application -> application.id().equals(user.id()))
                .findFirst()
                .orElseThrow();
        assertThat(pending.applicantName()).isEqualTo("Ayşe Yılmaz");
        assertThat(pending.applicantEmail()).isEqualTo("ayse@ornek.com");
    }

    @Test
    void missingNamePartsAreLeftOut() {
        CurrentUser user = new CurrentUser(UUID.randomUUID(), "ali@ornek.com", "Ali", null, List.of("customer"));

        SellerResponse response = sellerService.apply(user, new SellerApplicationRequest("Ali Kırtasiye", null,
                "05551112244"));

        assertThat(response.applicantName()).isEqualTo("Ali");
    }
}
