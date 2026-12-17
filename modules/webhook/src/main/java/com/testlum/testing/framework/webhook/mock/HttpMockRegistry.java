package com.testlum.testing.framework.webhook.mock;

import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.inbound.server.dto.InboundRequest;
import com.testlum.testing.framework.webhook.WebhookEndpoint;
import lombok.extern.slf4j.Slf4j;

import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Mocks registered by <mock> steps. A mock is active until the scenario that registered it finishes.
 * <p>
 * A request routed to a webhook endpoint gets the response of the most specific active mock on that endpoint
 * that matches it, the newest of equally specific ones, whichever scenario registered it.
 */
@Slf4j
public class HttpMockRegistry {

    private static final Comparator<HttpMock> MOST_SPECIFIC_FIRST =
            Comparator.comparingInt((HttpMock mock) -> mock.getRequestMatcher().specificity()).reversed();

    private final List<RegisteredMock> mocks = new CopyOnWriteArrayList<>();
    private final Set<Object> runningScenarios = Collections.synchronizedSet(
            Collections.newSetFromMap(new IdentityHashMap<>()));

    public ScenarioMocks scenarioStarted(final Object scenario) {
        runningScenarios.add(scenario);
        return new ScenarioMocks(scenario);
    }

    public void register(final Object scenario, final HttpMock mock) {
        if (!runningScenarios.contains(scenario)) {
            throw new DefaultFrameworkException("Mock %s can be registered only while its scenario runs", mock);
        }
        mocks.add(0, new RegisteredMock(scenario, mock));
    }

    /**
     * The active mock that answers the request routed to the endpoint.
     */
    public Optional<HttpMock> findMatching(final WebhookEndpoint endpoint, final InboundRequest request) {
        return mocks.stream()
                .map(RegisteredMock::mock)
                .filter(mock -> matches(mock, endpoint, request))
                .sorted(MOST_SPECIFIC_FIRST)
                .findFirst();
    }

    public int size() {
        return mocks.size();
    }

    private static boolean matches(final HttpMock mock, final WebhookEndpoint endpoint, final InboundRequest request) {
        try {
            return mock.matches(endpoint, request);
        } catch (RuntimeException e) {
            log.debug("Mock {} failed to match {}: {}", mock, request, e.getMessage());
            return false;
        }
    }

    private void scenarioFinished(final Object scenario) {
        runningScenarios.remove(scenario);
        List<HttpMock> finished = mocks.stream()
                .filter(registered -> registered.scenario() == scenario)
                .map(RegisteredMock::mock)
                .toList();
        mocks.removeIf(registered -> registered.scenario() == scenario);
        finished.stream()
                .filter(mock -> mock.getHits() == 0)
                .forEach(mock -> log.warn("Mock {} got no requests during the scenario", mock));
    }

    private record RegisteredMock(Object scenario, HttpMock mock) {
    }

    public final class ScenarioMocks implements AutoCloseable {

        private final Object scenario;
        private final AtomicBoolean closed = new AtomicBoolean();

        private ScenarioMocks(final Object scenario) {
            this.scenario = scenario;
        }

        @Override
        public void close() {
            if (closed.compareAndSet(false, true)) {
                scenarioFinished(scenario);
            }
        }
    }
}
