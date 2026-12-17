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

        SellerResponse pending = sellerService.listApplications(SellerStatus.PENDING, "ayse@ornek", 0, 20)
                .content().getFirst();
        assertThat(pending.id()).isEqualTo(user.id());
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

    @Test
    void searchFindsStoreNameApplicantNameAndEmailIgnoringCase() {
        CurrentUser user = new CurrentUser(UUID.randomUUID(), "zeynep@ornek.com", "Zeynep", "Kaya", List.of("customer"));
        sellerService.apply(user, new SellerApplicationRequest("Kaya Çiçekçilik", null, "05551112255"));

        for (String query : List.of("ÇİÇEK", "zeynep kaya", "ZEYNEP@ORNEK")) {
            assertThat(sellerService.listApplications(SellerStatus.PENDING, query, 0, 20).content())
                    .as(query)
                    .extracting(SellerResponse::id)
                    .containsExactly(user.id());
        }
        assertThat(sellerService.listApplications(SellerStatus.APPROVED, "zeynep", 0, 20).content()).isEmpty();
    }

    @Test
    void approvedApplicationsArePaged() {
        var page = sellerService.listApplications(SellerStatus.APPROVED, null, 0, 5);

        assertThat(page.content()).hasSize(5);
        assertThat(page.totalElements()).isGreaterThan(5);
    }
}
