package com.selimcagan.paymentsimulator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest(properties = "simulator.slow-delay=300ms")
@AutoConfigureMockMvc
class ChargeControllerTest {

    private static final String APPROVED_CARD = "4242424242424242";
    private static final String DECLINED_CARD = "4000000000000002";
    private static final String SLOW_CARD = "4000000000000101";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void approvedCardIsApproved() throws Exception {
        charge(newKey(), body("ORD-1", "150.00", APPROVED_CARD))
                .andExpect(status().isOk())
                .andExpect(header().string(ChargeController.REPLAYED_HEADER, "false"))
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.declineReason").isEmpty())
                .andExpect(jsonPath("$.reference").value("ORD-1"))
                .andExpect(jsonPath("$.amount").value(150.00))
                .andExpect(jsonPath("$.cardLast4").value("4242"))
                .andExpect(jsonPath("$.paymentId").isNotEmpty());
    }

    @Test
    void declinedCardIsDeclined() throws Exception {
        charge(newKey(), body("ORD-2", "99.90", DECLINED_CARD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DECLINED"))
                .andExpect(jsonPath("$.declineReason").value("CARD_DECLINED"));
    }

    @Test
    void unknownCardIsDeclined() throws Exception {
        charge(newKey(), body("ORD-3", "10.00", "5555555555554444"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DECLINED"))
                .andExpect(jsonPath("$.declineReason").value("UNKNOWN_TEST_CARD"));
    }

    @Test
    void slowCardWaitsBeforeApproving() throws Exception {
        long start = System.nanoTime();

        charge(newKey(), body("ORD-4", "20.00", SLOW_CARD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        long elapsedMillis = (System.nanoTime() - start) / 1_000_000;
        assertThat(elapsedMillis).isGreaterThanOrEqualTo(300);
    }

    @Test
    void sameKeyAndBodyReturnsFirstResponse() throws Exception {
        String key = newKey();
        String body = body("ORD-5", "75.50", APPROVED_CARD);

        MvcResult first = charge(key, body)
                .andExpect(header().string(ChargeController.REPLAYED_HEADER, "false"))
                .andReturn();
        MvcResult second = charge(key, body)
                .andExpect(status().isOk())
                .andExpect(header().string(ChargeController.REPLAYED_HEADER, "true"))
                .andReturn();

        assertThat(second.getResponse().getContentAsString())
                .isEqualTo(first.getResponse().getContentAsString());
    }

    @Test
    void sameKeyWithDifferentBodyIsConflict() throws Exception {
        String key = newKey();
        charge(key, body("ORD-6", "10.00", APPROVED_CARD)).andExpect(status().isOk());

        charge(key, body("ORD-6", "20.00", APPROVED_CARD))
                .andExpect(status().isConflict());
    }

    @Test
    void completedChargeIsFoundByKey() throws Exception {
        String key = newKey();
        MvcResult charged = charge(key, body("ORD-9", "45.00", APPROVED_CARD)).andReturn();

        MvcResult found = mockMvc.perform(get("/api/v1/charges/{key}", key))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(found.getResponse().getContentAsString())
                .isEqualTo(charged.getResponse().getContentAsString());
    }

    @Test
    void unknownKeyIsNotFound() throws Exception {
        mockMvc.perform(get("/api/v1/charges/{key}", newKey())).andExpect(status().isNotFound());
    }

    @Test
    void chargeStillProcessingIsAccepted() throws Exception {
        String key = newKey();
        CompletableFuture<Void> slowCharge = CompletableFuture.runAsync(() -> {
            try {
                charge(key, body("ORD-10", "20.00", SLOW_CARD));
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });

        // İstek simülatöre ulaşana kadar 404, işlenirken 202, bitince 200 döner.
        List<Integer> statuses = new ArrayList<>();
        long deadline = System.nanoTime() + 5_000_000_000L;
        int last = 0;
        while (last != 200 && System.nanoTime() < deadline) {
            last = mockMvc.perform(get("/api/v1/charges/{key}", key)).andReturn().getResponse().getStatus();
            statuses.add(last);
            Thread.sleep(20);
        }
        slowCharge.join();

        assertThat(statuses).contains(202).endsWith(200);
    }

    @Test
    void missingIdempotencyKeyIsBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/charges")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("ORD-7", "10.00", APPROVED_CARD)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void invalidBodyIsBadRequest() throws Exception {
        charge(newKey(), body("ORD-8", "-5.00", "1234"))
                .andExpect(status().isBadRequest());
    }

    private ResultActions charge(String key, String body) throws Exception {
        return mockMvc.perform(post("/api/v1/charges")
                .header(ChargeController.IDEMPOTENCY_KEY_HEADER, key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private static String newKey() {
        return UUID.randomUUID().toString();
    }

    private static String body(String reference, String amount, String cardNumber) {
        return """
                {"reference":"%s","amount":%s,"currency":"TRY","cardNumber":"%s"}
                """.formatted(reference, amount, cardNumber);
    }
}
