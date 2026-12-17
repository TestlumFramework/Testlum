package com.testlum.testing.framework.webhook.mock;

import com.testlum.testing.framework.inbound.server.server.impl.JdkInboundServer;
import com.testlum.testing.framework.webhook.BufferedWebhook;
import com.testlum.testing.framework.webhook.WebhookBuffer;
import com.testlum.testing.framework.webhook.WebhookEndpoint;
import com.testlum.testing.framework.webhook.WebhookIntegrationRegistry;
import com.testlum.testing.framework.webhook.WebhookMatcherType;
import com.testlum.testing.framework.webhook.WebhookMatchers;
import com.testlum.testing.framework.webhook.WebhookRequestHandler;
import com.testlum.testing.model.scenario.Mock;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static com.testlum.testing.framework.webhook.mock.MockModels.bodyKey;
import static com.testlum.testing.framework.webhook.mock.MockModels.header;
import static com.testlum.testing.framework.webhook.mock.MockModels.mock;
import static com.testlum.testing.framework.webhook.mock.MockModels.request;
import static com.testlum.testing.framework.webhook.mock.MockModels.response;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class HttpMockServerFlowTest {

    private static final String APPROVED = "{\"status\": \"APPROVED\"}";

    private final HttpClient sender = HttpClient.newHttpClient();
    private final WebhookBuffer buffer = new WebhookBuffer(100);
    private final HttpMockRegistry mocks = new HttpMockRegistry();
    private final WebhookIntegrationRegistry integrations = new WebhookIntegrationRegistry();
    private final WebhookEndpoint bank =
            new WebhookEndpoint("/bank/**", WebhookMatcherType.BODY_KEY, "card.number");
    private final Object scenario = new Object();
    private JdkInboundServer server;
    private WebhookBuffer.ScenarioScope scenarioWebhooks;
    private HttpMockRegistry.ScenarioMocks scenarioMocks;

    @BeforeEach
    void startServerAndScenario() {
        integrations.register("dev", "BANK", bank);
        server = new JdkInboundServer(true, "127.0.0.1", 0, 10, new WebhookRequestHandler(integrations, buffer, mocks));
        server.start();
        scenarioWebhooks = buffer.scenarioStarted();
        scenarioMocks = mocks.scenarioStarted(scenario);
    }

    @AfterEach
    void finishScenarioAndStopServer() {
        scenarioMocks.close();
        scenarioWebhooks.close();
        server.stop(Duration.ZERO);
    }

    @Test
    void matchingRequestGetsTheMockResponseAtOnce() throws Exception {
        register(mock("BANK",
                request("POST", "/bank/v1/payments", bodyKey("card.number", "4111")),
                response(200, "bank_approved.json", header("X-Bank-Id", "7"))), APPROVED);

        HttpResponse<String> response = send("/bank/v1/payments", card("4111")).get(5, TimeUnit.SECONDS);

        assertEquals(200, response.statusCode());
        assertEquals(APPROVED, response.body());
        assertEquals("application/json; charset=utf-8", response.headers().firstValue("Content-Type").orElse(""));
        assertEquals("7", response.headers().firstValue("X-Bank-Id").orElse(""));
    }

    @Test
    void mockedRequestIsVerifiedByAWebhookStepThatCannotChangeTheResponse() throws Exception {
        register(mock("BANK", request("POST", "/bank/v1/payments"), response(201, "a.json")), APPROVED);
        assertEquals(201, send("/bank/v1/payments", card("4111")).get(5, TimeUnit.SECONDS).statusCode());

        BufferedWebhook verified = claim("4111");

        assertEquals(card("4111"), new String(verified.getRequest().getBody(), StandardCharsets.UTF_8));
        assertEquals(201, verified.reply(500), "the sender already got the mock's response");
    }

    @Test
    void requestThatNoMockMatchesWaitsForAWebhookStep() throws Exception {
        register(mock("BANK", request(null, null, bodyKey("card.number", "4111")), response(200, null)), null);

        CompletableFuture<HttpResponse<String>> unmocked = send("/bank/v1/payments", card("5555"));
        TimeUnit.MILLISECONDS.sleep(300);
        assertFalse(unmocked.isDone(), "the sender waits for a <webhook> step");

        claim("5555").reply(503);
        assertEquals(503, unmocked.get(5, TimeUnit.SECONDS).statusCode());
    }

    @Test
    void laterMockOverridesTheEarlierOne() throws Exception {
        register(mock("BANK", null, response(200, null)), null);
        assertEquals(200, send("/bank/v1/payments", card("4111")).get(5, TimeUnit.SECONDS).statusCode());

        register(mock("BANK", null, response(402, null)), null);
        assertEquals(402, send("/bank/v1/payments", card("4111")).get(5, TimeUnit.SECONDS).statusCode());
    }

    @Test
    void mocksStopAnsweringWhenTheScenarioFinishes() throws Exception {
        register(mock("BANK", null, response(200, null)), null);

        scenarioMocks.close();
        scenarioWebhooks.close();

        assertEquals(404, send("/bank/v1/payments", card("4111")).get(5, TimeUnit.SECONDS).statusCode());
        assertEquals(0, mocks.size());
    }

    private void register(final Mock mock, final String body) {
        mocks.register(scenario, new HttpMockFactory(integrations).create(mock, bank, body));
    }

    private BufferedWebhook claim(final String cardNumber) {
        return buffer.claim(bank, WebhookMatchers.forStep("BANK", bank, cardNumber), Duration.ofSeconds(5))
                .orElseThrow();
    }

    private static String card(final String number) {
        return "{\"card\": {\"number\": \"" + number + "\"}}";
    }

    private CompletableFuture<HttpResponse<String>> send(final String path, final String body) {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.getPort() + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return sender.sendAsync(request, HttpResponse.BodyHandlers.ofString());
    }
}
