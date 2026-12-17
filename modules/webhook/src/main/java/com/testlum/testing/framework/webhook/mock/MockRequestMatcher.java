package com.testlum.testing.framework.webhook.mock;

import com.testlum.testing.framework.inbound.server.dto.InboundRequest;
import com.testlum.testing.framework.webhook.matcher.HeaderMatchStrategy;
import com.testlum.testing.framework.webhook.matcher.JsonPathMatchStrategy;
import com.testlum.testing.framework.webhook.matcher.MethodMatchStrategy;
import com.testlum.testing.framework.webhook.matcher.PathPatternMatchStrategy;
import com.testlum.testing.framework.webhook.matcher.QueryParamMatchStrategy;
import com.testlum.testing.framework.webhook.matcher.WebhookMatchStrategy;
import org.springframework.web.util.pattern.PathPattern;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class MockRequestMatcher implements WebhookMatchStrategy {

    private static final String ANY_REQUEST = "any request";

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

    @Override
    public String toString() {
        if (conditions.isEmpty()) {
            return ANY_REQUEST;
        }
        String requestLine = describe(true, " ");
        String others = describe(false, ", ");
        return Stream.of(requestLine, others).filter(part -> !part.isEmpty()).collect(Collectors.joining(", "));
    }

    private String describe(final boolean requestLine, final String delimiter) {
        return conditions.stream()
                .filter(condition -> condition.requestLine() == requestLine)
                .map(Condition::description)
                .collect(Collectors.joining(delimiter));
    }

    private record Condition(String description, WebhookMatchStrategy strategy, boolean requestLine) {
    }

    public static final class Builder {

        private final List<Condition> conditions = new ArrayList<>();

        private Builder() {
        }

        public Builder method(final String method) {
            return add(new Condition(method.toUpperCase(Locale.ROOT), new MethodMatchStrategy(method), true));
        }

        public Builder path(final PathPattern path) {
            return add(new Condition(path.getPatternString(), new PathPatternMatchStrategy(path), true));
        }

        public Builder header(final String name, final String value) {
            return add(condition("header " + name + " = " + value, new HeaderMatchStrategy(name, value, false)));
        }

        public Builder queryParam(final String name, final String value) {
            return add(condition("query param " + name + " = " + value,
                    new QueryParamMatchStrategy(name, value, false)));
        }

        public Builder bodyKey(final String key, final String value) {
            return add(condition("body key " + key + " = " + value, new JsonPathMatchStrategy(key, value)));
        }

        public MockRequestMatcher build() {
            return new MockRequestMatcher(conditions);
        }

        private static Condition condition(final String description, final WebhookMatchStrategy strategy) {
            return new Condition(description, strategy, false);
        }

        private Builder add(final Condition condition) {
            conditions.add(condition);
            return this;
        }
    }
}
