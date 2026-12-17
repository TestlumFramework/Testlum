package com.testlum.testing.framework.webhook.mock;

import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.inbound.server.dto.InboundRequest;
import com.testlum.testing.framework.inbound.server.util.InboundResponseFactory;
import com.testlum.testing.framework.webhook.WebhookEndpoint;
import com.testlum.testing.framework.webhook.WebhookMatcherType;
import org.junit.jupiter.api.Test;

import static com.testlum.testing.framework.webhook.mock.MockModels.inbound;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HttpMockRegistryTest {

    private final HttpMockRegistry registry = new HttpMockRegistry();
    private final WebhookEndpoint bank = new WebhookEndpoint(null, "/bank/**", WebhookMatcherType.NONE, null);
    private final WebhookEndpoint shop = new WebhookEndpoint(null, "/shop/**", WebhookMatcherType.NONE, null);
    private final Object scenario = new Object();

    @Test
    void newestMatchingMockAnswers() {
        registry.scenarioStarted(scenario);
        HttpMock approve = mock(bank, "4111", 200);
        HttpMock decline = mock(bank, "4111", 402);
        HttpMock otherCard = mock(bank, "5555", 200);
        registry.register(scenario, approve);
        registry.register(scenario, decline);
        registry.register(scenario, otherCard);

        assertSame(decline, registry.findMatching(bank, card("4111")).orElseThrow());
        assertSame(otherCard, registry.findMatching(bank, card("5555")).orElseThrow());
        assertTrue(registry.findMatching(bank, card("9999")).isEmpty());
    }

    @Test
    void mockAnswersOnlyRequestsRoutedToItsEndpoint() {
        registry.scenarioStarted(scenario);
        registry.register(scenario, mock(bank, "4111", 200));

        assertTrue(registry.findMatching(shop, card("4111")).isEmpty());
    }

    @Test
    void mocksAreRemovedWhenTheirScenarioFinishes() {
        Object parallel = new Object();
        final HttpMockRegistry.ScenarioMocks mine = registry.scenarioStarted(scenario);
        registry.scenarioStarted(parallel);
        registry.register(scenario, mock(bank, "4111", 200));
        HttpMock parallelMock = mock(bank, "5555", 200);
        registry.register(parallel, parallelMock);

        mine.close();

        assertEquals(1, registry.size());
        assertTrue(registry.findMatching(bank, card("4111")).isEmpty());
        assertSame(parallelMock, registry.findMatching(bank, card("5555")).orElseThrow());
    }

    @Test
    void mockCanBeRegisteredOnlyWhileItsScenarioRuns() {
        HttpMock mock = mock(bank, "4111", 200);

        assertThrows(DefaultFrameworkException.class, () -> registry.register(scenario, mock));

        registry.scenarioStarted(scenario).close();
        assertThrows(DefaultFrameworkException.class, () -> registry.register(scenario, mock));
    }

    @Test
    void answeringCountsHits() {
        HttpMock mock = mock(bank, "4111", 201);

        assertEquals(201, mock.answer().getStatus());
        mock.answer();

        assertEquals(2, mock.getHits());
    }

    private static HttpMock mock(final WebhookEndpoint endpoint, final String cardNumber, final int status) {
        MockRequestMatcher matcher = MockRequestMatcher.builder().bodyKey("card.number", cardNumber).build();
        return new HttpMock("BANK", endpoint, matcher, InboundResponseFactory.status(status));
    }

    private static InboundRequest card(final String number) {
        return inbound("POST", "/bank/pay", "{\"card\": {\"number\": \"" + number + "\"}}");
    }
}
