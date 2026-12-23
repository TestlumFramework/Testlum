package com.testlum.testing.framework.webhook;

import com.testlum.testing.framework.inbound.server.dto.InboundRequest;
import com.testlum.testing.framework.inbound.server.util.InboundResponseFactory;
import com.testlum.testing.framework.webhook.matcher.WebhookMatchStrategy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static com.testlum.testing.framework.webhook.WebhookEndpointTest.endpoint;
import static com.testlum.testing.framework.webhook.WebhookMatchersTest.request;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebhookBufferTest {

    private final WebhookEndpoint endpoint =
            endpoint("/hook", WebhookMatcherType.HEADER, "X-User-Id");
    private final WebhookBuffer buffer = new WebhookBuffer(100);
    private WebhookBuffer.ScenarioScope scenario;

    @BeforeEach
    void startScenario() {
        scenario = buffer.scenarioStarted();
    }

    @Test
    void claimsWebhookThatArrivedBeforeTheStep() {
        BufferedWebhook arrived = buffer.add(webhookFor("42"), endpoint);

        Optional<BufferedWebhook> claimed = buffer.claim(endpoint, matcherFor("42"), Duration.ZERO);

        assertSame(arrived, claimed.orElseThrow());
        assertEquals(0, buffer.size(endpoint));
    }

    @Test
    void waitsForWebhookThatArrivesLater() throws Exception {
        CompletableFuture<Optional<BufferedWebhook>> step = CompletableFuture.supplyAsync(
                () -> buffer.claim(endpoint, matcherFor("42"), Duration.ofSeconds(5)));
        TimeUnit.MILLISECONDS.sleep(200);
        BufferedWebhook arrived = buffer.add(webhookFor("42"), endpoint);

        assertSame(arrived, step.get(5, TimeUnit.SECONDS).orElseThrow());
    }

    @Test
    void claimsOnlyMatchingWebhooksOldestFirst() {
        buffer.add(webhookFor("7"), endpoint);
        BufferedWebhook first = buffer.add(webhookFor("42"), endpoint);
        BufferedWebhook second = buffer.add(webhookFor("42"), endpoint);

        assertSame(first, buffer.claim(endpoint, matcherFor("42"), Duration.ZERO).orElseThrow());
        assertSame(second, buffer.claim(endpoint, matcherFor("42"), Duration.ZERO).orElseThrow());
        assertTrue(buffer.claim(endpoint, matcherFor("42"), Duration.ZERO).isEmpty());
        assertEquals(1, buffer.size(endpoint), "the non-matching webhook stays for its own step");
    }

    @Test
    void timesOutWhenNothingMatches() {
        buffer.add(webhookFor("7"), endpoint);
        long start = System.nanoTime();

        assertTrue(buffer.claim(endpoint, matcherFor("42"), Duration.ofMillis(300)).isEmpty());
        assertTrue(Duration.ofNanos(System.nanoTime() - start).toMillis() >= 250);
    }

    @Test
    void throwingMatcherDoesNotBreakTheStep() {
        buffer.add(webhookFor("42"), endpoint);
        WebhookMatchStrategy broken = request -> {
            throw new IllegalStateException("boom");
        };

        assertTrue(buffer.claim(endpoint, broken, Duration.ZERO).isEmpty());
    }

    @Test
    void dropsOldestWhenFullAndRepliesToItsSender() {
        WebhookBuffer small = new WebhookBuffer(2);
        small.scenarioStarted();
        BufferedWebhook oldest = small.add(webhookFor("1"), endpoint);
        small.add(webhookFor("2"), endpoint);
        small.add(webhookFor("3"), endpoint);

        assertTrue(oldest.isReplied());
        assertEquals(2, small.size(endpoint));
        assertEquals(404, oldest.reply(500), "the sender already got 404");
    }

    @Test
    void keepsUnclaimedWebhookUntilTheScenarioFinishesThenRepliesNotFound() {
        BufferedWebhook unclaimed = buffer.add(webhookFor("42"), endpoint);
        assertFalse(unclaimed.isReplied(), "the sender waits while the scenario runs");

        scenario.close();

        assertEquals(404, unclaimed.reply(200), "the sender got 404");
        assertEquals(0, buffer.size(endpoint));
    }

    @Test
    void claimedWebhookKeepsTheStatusOfTheStep() {
        BufferedWebhook claimed = buffer.add(webhookFor("42"), endpoint);
        buffer.claim(endpoint, matcherFor("42"), Duration.ZERO).orElseThrow().reply(201);

        scenario.close();

        assertEquals(201, claimed.reply(404));
    }

    @Test
    void webhookArrivingWhileNoScenarioRunsGetsNotFoundAtOnce() {
        scenario.close();

        BufferedWebhook orphan = buffer.add(webhookFor("42"), endpoint);

        assertEquals(404, orphan.awaitReplyStatus());
        assertEquals(0, buffer.size(endpoint));
    }

    @Test
    void parallelScenarioKeepsOnlyWebhooksThatArrivedWhileItRuns() {
        BufferedWebhook beforeSecondScenario = buffer.add(webhookFor("1"), endpoint);
        WebhookBuffer.ScenarioScope secondScenario = buffer.scenarioStarted();
        BufferedWebhook duringBothScenarios = buffer.add(webhookFor("2"), endpoint);

        scenario.close();
        assertAll(
                () -> assertTrue(beforeSecondScenario.isReplied(), "only the finished scenario could claim it"),
                () -> assertFalse(duringBothScenarios.isReplied(), "the second scenario can still claim it"));
        secondScenario.close();

        assertEquals(404, duringBothScenarios.reply(200), "released when the second scenario finished too");
    }

    @Test
    void webhookAnsweredByMockIsKeptForVerificationWithTheMockResponse() {
        BufferedWebhook mocked = new BufferedWebhook(webhookFor("42"), endpoint);
        mocked.reply(InboundResponseFactory.json(201, "{\"approved\": true}"));
        buffer.add(mocked);

        BufferedWebhook claimed = buffer.claim(endpoint, matcherFor("42"), Duration.ZERO).orElseThrow();

        assertSame(mocked, claimed);
        assertEquals(201, claimed.reply(200), "the sender already got the mock's response");
    }

    @Test
    void releasingWebhookAnsweredByMockKeepsTheMockResponse() {
        BufferedWebhook mocked = new BufferedWebhook(webhookFor("42"), endpoint);
        mocked.reply(InboundResponseFactory.status(202));
        buffer.add(mocked);

        scenario.close();

        assertEquals(0, buffer.size(endpoint));
        assertFalse(mocked.releaseUnclaimed(), "already answered by the mock");
        assertEquals(202, mocked.awaitReplyStatus());
    }

    private InboundRequest webhookFor(final String userId) {
        return request("/hook", Map.of("X-User-Id", List.of(userId)), Map.of(), "{}");
    }

    private WebhookMatchStrategy matcherFor(final String userId) {
        return WebhookMatchers.forStep("A", endpoint, userId);
    }
}
