package com.testlum.testing.framework.webhook;

import com.testlum.testing.framework.exception.DefaultFrameworkException;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static com.testlum.testing.framework.webhook.WebhookEndpointTest.endpoint;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebhookIntegrationRegistryTest {

    @Test
    void samePathInSeveralEnvironmentsIsOneRoute() {
        WebhookIntegrationRegistry registry = new WebhookIntegrationRegistry();
        registry.register("dev", "PAYMENT", endpoint("https://dev.app/hooks/pay", WebhookMatcherType.NONE, null));
        registry.register("stage", "PAYMENT", endpoint("https://stage.app/hooks/pay", WebhookMatcherType.NONE, null));

        assertEquals(1, registry.getEndpoints().size());
        assertSame(registry.find("PAYMENT", "dev").orElseThrow(), registry.find("PAYMENT", "stage").orElseThrow());
        assertTrue(registry.find("PAYMENT", "prod").isEmpty());
    }

    @Test
    void samePathWithDifferentSettingsIsRejected() {
        WebhookIntegrationRegistry registry = new WebhookIntegrationRegistry();
        registry.register("dev", "A", endpoint("https://x.app/hooks/pay", WebhookMatcherType.NONE, null));
        WebhookEndpoint otherStatus = new WebhookEndpoint("https://x.app/hooks/pay", 202,
                Duration.ofSeconds(5), WebhookMatcherType.NONE, null);

        assertThrows(DefaultFrameworkException.class, () -> registry.register("dev", "B", otherStatus));
    }

    @Test
    void exactPathWinsOverPathWithVariable() {
        WebhookIntegrationRegistry registry = new WebhookIntegrationRegistry();
        WebhookEndpoint byId = endpoint("https://x.app/orders/{id}", WebhookMatcherType.PATH_VAR, "id");
        WebhookEndpoint latest = endpoint("https://x.app/orders/latest", WebhookMatcherType.NONE, null);
        registry.register("dev", "BY_ID", byId);
        registry.register("dev", "LATEST", latest);

        assertSame(latest, registry.findByRequestPath("/orders/latest").orElseThrow());
        assertSame(byId, registry.findByRequestPath("/orders/42").orElseThrow());
        assertTrue(registry.findByRequestPath("/payments/42").isEmpty());
    }

    @Test
    void mostSpecificPatternGetsTheWebhookWhateverTheRegistrationOrder() {
        WebhookIntegrationRegistry registry = new WebhookIntegrationRegistry();
        WebhookEndpoint everything = endpoint("https://x.app/**", WebhookMatcherType.NONE, null);
        WebhookEndpoint hooks = endpoint("https://x.app/hooks/**", WebhookMatcherType.NONE, null);
        WebhookEndpoint oneSegment = endpoint("https://x.app/hooks/*", WebhookMatcherType.NONE, null);
        WebhookEndpoint refundByUser = endpoint("https://x.app/hooks/refunds/{userId}", WebhookMatcherType.NONE, null);
        WebhookEndpoint refunds = endpoint("https://x.app/hooks/refunds", WebhookMatcherType.NONE, null);
        registry.register("dev", "EVERYTHING", everything);
        registry.register("dev", "HOOKS", hooks);
        registry.register("dev", "ONE_SEGMENT", oneSegment);
        registry.register("dev", "REFUND_BY_USER", refundByUser);
        registry.register("dev", "REFUNDS", refunds);

        assertSame(refunds, registry.findByRequestPath("/hooks/refunds").orElseThrow());
        assertSame(refundByUser, registry.findByRequestPath("/hooks/refunds/42").orElseThrow());
        assertSame(oneSegment, registry.findByRequestPath("/hooks/payments").orElseThrow());
        assertSame(hooks, registry.findByRequestPath("/hooks/refunds/42/items").orElseThrow());
        assertSame(hooks, registry.findByRequestPath("/hooks").orElseThrow());
        assertSame(everything, registry.findByRequestPath("/other").orElseThrow());
        assertSame(everything, registry.findByRequestPath("/").orElseThrow());
    }

    @Test
    void samePatternWithAnotherVariableNameIsRejected() {
        WebhookIntegrationRegistry registry = new WebhookIntegrationRegistry();
        registry.register("dev", "A", endpoint("https://x.app/orders/{id}", WebhookMatcherType.NONE, null));
        WebhookEndpoint otherName = endpoint("https://x.app/orders/{orderId}", WebhookMatcherType.NONE, null);

        assertThrows(DefaultFrameworkException.class, () -> registry.register("dev", "B", otherName));
    }
}
