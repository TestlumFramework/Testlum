package com.testlum.testing.framework.webhook.mock;

import com.testlum.testing.framework.inbound.server.dto.InboundRequest;
import com.testlum.testing.framework.webhook.WebhookEndpoint;
import com.testlum.testing.framework.webhook.WebhookMatchers;
import com.testlum.testing.framework.webhook.matcher.MethodMatchStrategy;
import com.testlum.testing.framework.webhook.matcher.WebhookMatchStrategy;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public final class MockRequestMatcher implements WebhookMatchStrategy {

    private static final String ANY_REQUEST = "any request";
    private static final int METHOD_WEIGHT = 1;
    private static final int MATCH_VALUE_WEIGHT = 2;

    private final List<Condition> conditions;

    private MockRequestMatcher(final List<Condition> conditions) {
        this.conditions = List.copyOf(conditions);
    }

    public static Builder builder() {
        return new Builder();
    }

    @Override
    public boolean matches(final InboundRequest request) {
        return conditions.stream().allMatch(condition -> condition.strategy().matches(request));
    }

    public int specificity() {
        return conditions.stream().mapToInt(Condition::weight).sum();
    }

    @Override
    public String toString() {
        if (conditions.isEmpty()) {
            return ANY_REQUEST;
        }
        return conditions.stream().map(Condition::description).collect(Collectors.joining(", "));
    }

    private record Condition(String description, WebhookMatchStrategy strategy, int weight) {
    }

    public static final class Builder {

        private final List<Condition> conditions = new ArrayList<>();

        private Builder() {
        }

        public Builder method(final String method) {
            return add(new Condition(method.toUpperCase(Locale.ROOT), new MethodMatchStrategy(method), METHOD_WEIGHT));
        }

        public Builder matchValue(final WebhookEndpoint endpoint, final String value) {
            String description = String.format("%s %s = %s",
                    WebhookMatchers.describe(endpoint.getMatcherType()), endpoint.getMatcherKey(), value);
            return add(new Condition(description, WebhookMatchers.forValue(endpoint, value), MATCH_VALUE_WEIGHT));
        }

        public MockRequestMatcher build() {
            return new MockRequestMatcher(conditions);
        }

        private Builder add(final Condition condition) {
            conditions.add(condition);
            return this;
        }
    }
}
