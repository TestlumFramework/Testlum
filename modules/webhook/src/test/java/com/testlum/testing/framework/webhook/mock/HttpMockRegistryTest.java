package com.testlum.testing.framework.webhook.mock;

import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.inbound.server.dto.InboundRequest;
import com.testlum.testing.framework.inbound.server.util.InboundResponseFactory;
import com.testlum.testing.framework.scenario.ScenarioContext;
import com.testlum.testing.framework.webhook.WebhookEndpoint;
import com.testlum.testing.framework.webhook.WebhookMatcherType;
import org.junit.jupiter.api.Test;

import java.util.HashMap;

import static com.testlum.testing.framework.webhook.mock.MockModelsForTest.inbound;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HttpMockRegistryTest {

    private final HttpMockRegistry registry = new HttpMockRegistry();
    private final WebhookEndpoint bank =
            new WebhookEndpoint(null, "/bank/**", WebhookMatcherType.BODY_KEY, "card.number");
    private final WebhookEndpoint shop =
            new WebhookEndpoint(null, "/shop/**", WebhookMatcherType.BODY_KEY, "card.number");
    private final ScenarioContext scenario = new ScenarioContext(new HashMap<>());

    @Test
    void newestOfEquallySpecificMocksAnswers() {
        registry.scenarioStarted(scenario);
        HttpMock approve = mock(bank, "4111", 200);
        HttpMock decline = mock(bank, "4111", 402);
        HttpMock otherCard = mock(bank, "5555", 200);
        registry.register(scenario, approve);
        registry.register(scenario, decline);
        registry.register(scenario, otherCard);

        assertSame(decline, registry.findByRequest(bank, card("4111")).orElseThrow());
        assertSame(otherCard, registry.findByRequest(bank, card("5555")).orElseThrow());
        assertTrue(registry.findByRequest(bank, card("9999")).isEmpty());
    }

    @Test
    void mostSpecificMatchingMockAnswersWhicheverIsNewer() {
        registry.scenarioStarted(scenario);
        HttpMock postCard = register(HttpMockMatcher.builder().method("POST").matchValue(bank, "4111"), 201);
        HttpMock anyMethodCard = register(HttpMockMatcher.builder().matchValue(bank, "4111"), 200);
        HttpMock post = register(HttpMockMatcher.builder().method("POST"), 202);
        final HttpMock fallback = register(HttpMockMatcher.builder(), 404);

        assertSame(postCard, registry.findByRequest(bank, card("4111")).orElseThrow());
        assertSame(anyMethodCard,
                registry.findByRequest(bank, inbound("PUT", "/bank/pay", cardBody("4111"))).orElseThrow());
        assertSame(post, registry.findByRequest(bank, card("5555")).orElseThrow());
        assertSame(fallback, registry.findByRequest(bank, inbound("GET", "/bank/pay", "")).orElseThrow());
    }

    @Test
    void mockAnswersOnlyRequestsRoutedToItsEndpoint() {
        registry.scenarioStarted(scenario);
        registry.register(scenario, mock(bank, "4111", 200));

        assertTrue(registry.findByRequest(shop, card("4111")).isEmpty());
    }

    @Test
    void mocksAreRemovedWhenTheirScenarioFinishes() {
        ScenarioContext parallel = new ScenarioContext(new HashMap<>());
        final HttpMockRegistry.ScenarioScope mine = registry.scenarioStarted(scenario);
        registry.scenarioStarted(parallel);
        registry.register(scenario, mock(bank, "4111", 200));
        HttpMock parallelMock = mock(bank, "5555", 200);
        registry.register(parallel, parallelMock);

        mine.close();

        assertEquals(1, registry.size());
        assertTrue(registry.findByRequest(bank, card("4111")).isEmpty());
        assertSame(parallelMock, registry.findByRequest(bank, card("5555")).orElseThrow());
    }

    @Test
    void mockCanBeRegisteredOnlyWhileItsScenarioRuns() {
        HttpMock mock = mock(bank, "4111", 200);

        assertThrows(DefaultFrameworkException.class, () -> registry.register(scenario, mock));

        registry.scenarioStarted(scenario).close();
        assertThrows(DefaultFrameworkException.class, () -> registry.register(scenario, mock));
    }

    @Test
    void respondingCountsHits() {
        HttpMock mock = mock(bank, "4111", 201);

        assertEquals(201, mock.respond().getStatus());
        mock.respond();

        assertEquals(2, mock.getHits());
    }

    private HttpMock register(final HttpMockMatcher.Builder matcher, final int status) {
        HttpMock mock = new HttpMock("BANK", bank, matcher.build(), InboundResponseFactory.status(status));
        registry.register(scenario, mock);
        return mock;
    }

    private static HttpMock mock(final WebhookEndpoint endpoint, final String cardNumber, final int status) {
        HttpMockMatcher matcher = HttpMockMatcher.builder().matchValue(endpoint, cardNumber).build();
        return new HttpMock("BANK", endpoint, matcher, InboundResponseFactory.status(status));
    }

    private static InboundRequest card(final String number) {
        return inbound("POST", "/bank/pay", cardBody(number));
    }

    private static String cardBody(final String number) {
        return "{\"card\": {\"number\": \"" + number + "\"}}";
    }
}
