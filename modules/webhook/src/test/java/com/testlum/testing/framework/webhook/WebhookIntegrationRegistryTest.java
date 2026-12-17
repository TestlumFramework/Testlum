package com.testlum.testing.framework.webhook;

import com.testlum.testing.framework.exception.DefaultFrameworkException;
import org.junit.jupiter.api.Test;

import static com.testlum.testing.framework.webhook.WebhookEndpointTest.endpoint;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebhookIntegrationRegistryTest {

    @Test
    void samePathInSeveralEnvironmentsIsOneRoute() {
        WebhookIntegrationRegistry registry = new WebhookIntegrationRegistry();
        registry.register("dev", "PAYMENT", endpoint("/hooks/pay", WebhookMatcherType.NONE, null));
        registry.register("stage", "PAYMENT", endpoint("/hooks/pay", WebhookMatcherType.NONE, null));

        assertEquals(1, registry.getEndpoints().size());
        assertSame(registry.find("PAYMENT", "dev").orElseThrow(), registry.find("PAYMENT", "stage").orElseThrow());
        assertTrue(registry.find("PAYMENT", "prod").isEmpty());
    }

    @Test
    void requireFailsForAliasNotConfiguredInTheEnvironment() {
        WebhookIntegrationRegistry registry = new WebhookIntegrationRegistry();
        WebhookEndpoint pay = endpoint("/hooks/pay", WebhookMatcherType.NONE, null);
        registry.register("dev", "PAYMENT", pay);

        assertSame(pay, registry.require("PAYMENT", "dev"));
        DefaultFrameworkException e = assertThrows(DefaultFrameworkException.class,
                () -> registry.require("PAYMENT", "prod"));
        assertTrue(e.getMessage().contains("'PAYMENT'") && e.getMessage().contains("'prod'"), e.getMessage());
    }

    @Test
    void samePathWithDifferentSettingsIsRejected() {
        WebhookIntegrationRegistry registry = new WebhookIntegrationRegistry();
        registry.register("dev", "A", endpoint("/hooks/pay", WebhookMatcherType.NONE, null));
        WebhookEndpoint otherMatcher = endpoint("/hooks/pay", WebhookMatcherType.HEADER, "X-Id");

        assertThrows(DefaultFrameworkException.class, () -> registry.register("dev", "B", otherMatcher));
    }

    @Test
    void exactPathWinsOverPathWithVariable() {
        WebhookIntegrationRegistry registry = new WebhookIntegrationRegistry();
        WebhookEndpoint byId = endpoint("/orders/{id}", WebhookMatcherType.PATH_VAR, "id");
        WebhookEndpoint latest = endpoint("/orders/latest", WebhookMatcherType.NONE, null);
        registry.register("dev", "BY_ID", byId);
        registry.register("dev", "LATEST", latest);

        assertSame(latest, registry.findByRequestPath("/orders/latest").orElseThrow());
        assertSame(byId, registry.findByRequestPath("/orders/42").orElseThrow());
        assertTrue(registry.findByRequestPath("/payments/42").isEmpty());
    }

    @Test
    void mostSpecificPatternGetsTheWebhookWhateverTheRegistrationOrder() {
        WebhookIntegrationRegistry registry = new WebhookIntegrationRegistry();
        WebhookEndpoint everything = endpoint("/**", WebhookMatcherType.NONE, null);
        WebhookEndpoint hooks = endpoint("/hooks/**", WebhookMatcherType.NONE, null);
        WebhookEndpoint oneSegment = endpoint("/hooks/*", WebhookMatcherType.NONE, null);
        WebhookEndpoint refundByUser = endpoint("/hooks/refunds/{userId}", WebhookMatcherType.NONE, null);
        WebhookEndpoint refunds = endpoint("/hooks/refunds", WebhookMatcherType.NONE, null);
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
        registry.register("dev", "A", endpoint("/orders/{id}", WebhookMatcherType.NONE, null));
        WebhookEndpoint otherName = endpoint("/orders/{orderId}", WebhookMatcherType.NONE, null);

        assertThrows(DefaultFrameworkException.class, () -> registry.register("dev", "B", otherName));
    }
}
