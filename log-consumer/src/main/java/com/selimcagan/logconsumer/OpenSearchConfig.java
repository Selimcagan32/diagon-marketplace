package com.selimcagan.logconsumer;

import org.apache.hc.core5.http.HttpHost;
import org.apache.hc.core5.util.Timeout;
import org.opensearch.client.json.jackson.JacksonJsonpMapper;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.transport.OpenSearchTransport;
import org.opensearch.client.transport.httpclient5.ApacheHttpClient5TransportBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.URISyntaxException;

/**
 * OpenSearch istemcisi. Spring Boot OpenSearch için hazır ayar getirmediği için istemci burada kurulur.
 * Bağlantılar transport'tadır; servis kapanırken Spring transport'u kapatır.
 */
@Configuration
public class OpenSearchConfig {

    @Bean
    OpenSearchTransport openSearchTransport(LogConsumerProperties properties) throws URISyntaxException {
        HttpHost host = HttpHost.create(properties.opensearchUrl());
        return ApacheHttpClient5TransportBuilder.builder(host)
                .setMapper(new JacksonJsonpMapper())
                .setConnectionConfigCallback(config -> config
                        .setConnectTimeout(Timeout.of(properties.connectTimeout())))
                .setRequestConfigCallback(config -> config
                        .setResponseTimeout(Timeout.of(properties.responseTimeout())))
                .build();
    }

    @Bean
    OpenSearchClient openSearchClient(OpenSearchTransport transport) {
        return new OpenSearchClient(transport);
    }
}
