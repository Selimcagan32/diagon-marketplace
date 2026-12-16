package com.selimcagan.diagon.search;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch.generic.Body;
import org.opensearch.client.opensearch.generic.Request;
import org.opensearch.client.opensearch.generic.Requests;
import org.opensearch.client.opensearch.generic.Response;
import org.opensearch.client.opensearch.indices.analyze.AnalyzeToken;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * İndeks gerçek OpenSearch'te, gerçek indeksten ayrı bir test indeksinde denenir;
 * test indeksi her testten önce ve sonra silinir. Kafka dinleyicisi kapalıdır; bu testlerin
 * uygulaması gerçek olayları test indeksine yazmaz.
 */
@SpringBootTest(properties = {
        "diagon.search.product-index=" + ProductIndexTest.TEST_INDEX,
        "spring.kafka.listener.auto-startup=false"})
class ProductIndexTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    static final String TEST_INDEX = "products-index-test";

    @Autowired
    private ProductIndex productIndex;

    @Autowired
    private OpenSearchClient client;

    @BeforeEach
    @AfterEach
    void deleteTestIndex() throws IOException {
        client.indices().delete(d -> d.index(TEST_INDEX).ignoreUnavailable(true));
    }

    @Test
    void createsIndexOnlyOnce() throws IOException {
        assertThat(productIndex.ensureExists()).isTrue();
        assertThat(productIndex.ensureExists()).isFalse();
        assertThat(client.indices().exists(e -> e.index(TEST_INDEX)).value()).isTrue();
    }

    @Test
    void addsNewFieldsToExistingIndex() throws IOException {
        // Ek kategori alanı eklenmeden önceki tanımla açılmış bir indeks.
        ObjectNode definition = (ObjectNode) JSON.readTree(ProductIndex.readDefinition());
        ((ObjectNode) definition.get("mappings").get("properties")).remove("extraCategoryIds");
        Request create = Requests.builder()
                .method("PUT")
                .endpoint("/" + TEST_INDEX)
                .body(Body.from(JSON.writeValueAsBytes(definition), "application/json"))
                .build();
        try (Response response = client.generic().execute(create)) {
            assertThat(response.getStatus()).isEqualTo(200);
        }

        productIndex.updateMapping();

        var mapping = client.indices().getMapping(m -> m.index(TEST_INDEX)).result().get(TEST_INDEX).mappings();
        assertThat(mapping.properties()).containsKey("extraCategoryIds");
    }

    @Test
    void turkishAnalyzerLowercasesAndStems() throws IOException {
        productIndex.ensureExists();

        assertThat(analyze("turkish_text", "KULAKLIKLARI ve Kitap'ları İçin"))
                .containsExactly("kulaklık", "kitap");
    }

    @Test
    void foldedAnalyzerMatchesTextWrittenWithoutTurkishCharacters() throws IOException {
        productIndex.ensureExists();

        assertThat(analyze("turkish_folded", "Düdüklü Kulaklık"))
                .isEqualTo(analyze("turkish_folded", "duduklu kulaklik"))
                .containsExactly("duduklu", "kulaklik");
        // Ekli kelimede de iki yazım aynı köke iner.
        assertThat(analyze("turkish_folded", "Yüzüklerin"))
                .isEqualTo(analyze("turkish_folded", "yuzuklerin"));
    }

    private List<String> analyze(String analyzer, String text) throws IOException {
        return client.indices().analyze(a -> a.index(TEST_INDEX).analyzer(analyzer).text(text))
                .tokens().stream()
                .map(AnalyzeToken::token)
                .toList();
    }
}
