package com.testlum.testing.framework.webhook.mock;

import com.testlum.testing.framework.constant.ExceptionMessage;
import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.inbound.server.dto.InboundRequest;
import com.testlum.testing.framework.scenario.ScenarioContext;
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

@Slf4j
public class HttpMockRegistry {

    private static final Comparator<HttpMock> MOST_SPECIFIC_FIRST =
            Comparator.comparingInt((HttpMock mock) -> mock.getMatcher().specificity()).reversed();

    private final List<RegisteredMock> mocks = new CopyOnWriteArrayList<>();
    private final Set<ScenarioContext> runningScenarios = Collections.synchronizedSet(
            Collections.newSetFromMap(new IdentityHashMap<>()));

    public ScenarioScope scenarioStarted(final ScenarioContext scenario) {
        runningScenarios.add(scenario);
        return new ScenarioScope(scenario);
    }

    public void register(final ScenarioContext scenario, final HttpMock mock) {
        if (!runningScenarios.contains(scenario)) {
            throw new DefaultFrameworkException(ExceptionMessage.MOCK_REGISTERED_OUTSIDE_SCENARIO, mock);
        }
        mocks.add(0, new RegisteredMock(scenario, mock));
    }

    public Optional<HttpMock> findByRequest(final WebhookEndpoint endpoint, final InboundRequest request) {
        return mocks.stream()
                .map(RegisteredMock::mock)
                .filter(mock -> matches(mock, endpoint, request))
                .min(MOST_SPECIFIC_FIRST);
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

    private void scenarioFinished(final ScenarioContext scenario) {
        runningScenarios.remove(scenario);
        List<RegisteredMock> finished = mocks.stream()
                .filter(registered -> registered.scenario() == scenario)
                .toList();
        mocks.removeAll(finished);
        finished.stream()
                .map(RegisteredMock::mock)
                .filter(mock -> mock.getHits() == 0)
                .forEach(mock -> log.warn("Mock {} got no requests during the scenario", mock));
    }

    private record RegisteredMock(ScenarioContext scenario, HttpMock mock) {
    }

    public final class ScenarioScope implements AutoCloseable {

        private final ScenarioContext scenario;
        private final AtomicBoolean closed = new AtomicBoolean();

        private ScenarioScope(final ScenarioContext scenario) {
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
