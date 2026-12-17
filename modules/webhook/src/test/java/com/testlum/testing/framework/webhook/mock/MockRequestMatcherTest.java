package com.testlum.testing.framework.webhook.mock;

import com.testlum.testing.framework.util.WebhookUrlUtil;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.testlum.testing.framework.webhook.mock.MockModels.inbound;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MockRequestMatcherTest {

    private static final String CARD = "{\"card\": {\"number\": \"4111\"}}";

    @Test
    void withoutConditionsMatchesAnyRequest() {
        MockRequestMatcher matcher = MockRequestMatcher.builder().build();

        assertTrue(matcher.matches(inbound("GET", "/anything", "")));
        assertEquals("any request", matcher.toString());
    }

    @Test
    void methodIsCaseInsensitive() {
        MockRequestMatcher matcher = MockRequestMatcher.builder().method("post").build();

        assertTrue(matcher.matches(inbound("POST", "/v1/payments", "")));
        assertFalse(matcher.matches(inbound("GET", "/v1/payments", "")));
    }

    @Test
    void pathIsAPathPattern() {
        MockRequestMatcher matcher = MockRequestMatcher.builder()
                .path(WebhookUrlUtil.parsePathPattern("/v1/payments/{id}"))
                .build();

        assertTrue(matcher.matches(inbound("POST", "/v1/payments/7", "")));
        assertTrue(matcher.matches(inbound("POST", "/v1/payments/7/", "")), "trailing slash is ignored");
        assertFalse(matcher.matches(inbound("POST", "/v1/payments/7/refunds", "")));
        assertFalse(matcher.matches(inbound("POST", "/v1/payments", "")));
    }

    @Test
    void everyConditionMustHold() {
        MockRequestMatcher matcher = MockRequestMatcher.builder()
                .method("POST")
                .path(WebhookUrlUtil.parsePathPattern("/v1/payments"))
                .header("X-Api-Key", "secret")
                .queryParam("mode", "test")
                .bodyKey("card.number", "4111")
                .build();
        Map<String, List<String>> headers = Map.of("x-api-key", List.of("secret"));
        Map<String, List<String>> query = Map.of("mode", List.of("test"));

        assertTrue(matcher.matches(inbound("POST", "/v1/payments", headers, query, CARD)));
        assertFalse(matcher.matches(inbound("PUT", "/v1/payments", headers, query, CARD)));
        assertFalse(matcher.matches(inbound("POST", "/v1/refunds", headers, query, CARD)));
        assertFalse(matcher.matches(inbound("POST", "/v1/payments", Map.of(), query, CARD)));
        assertFalse(matcher.matches(inbound("POST", "/v1/payments", headers, Map.of(), CARD)));
        assertFalse(matcher.matches(inbound("POST", "/v1/payments", headers, query, "{\"card\": {}}")));
    }

    @Test
    void bodyKeyAcceptsJsonPathAndNeverMatchesNonJsonBody() {
        MockRequestMatcher matcher = MockRequestMatcher.builder().bodyKey("$.items[0].sku", "A-1").build();

        assertTrue(matcher.matches(inbound("POST", "/", "{\"items\": [{\"sku\": \"A-1\"}]}")));
        assertFalse(matcher.matches(inbound("POST", "/", "sku=A-1")));
    }

    @Test
    void describesTheRequestLineThenTheOtherConditions() {
        MockRequestMatcher matcher = MockRequestMatcher.builder()
                .method("post")
                .path(WebhookUrlUtil.parsePathPattern("/v1/payments"))
                .bodyKey("card.number", "4111")
                .header("X-Api-Key", "secret")
                .build();

        assertEquals("POST /v1/payments, body key card.number = 4111, header X-Api-Key = secret",
                matcher.toString());
    }
}
