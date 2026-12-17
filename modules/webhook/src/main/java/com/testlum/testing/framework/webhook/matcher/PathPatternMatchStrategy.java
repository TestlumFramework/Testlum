package com.testlum.testing.framework.webhook.matcher;

import com.testlum.testing.framework.inbound.server.dto.InboundRequest;
import com.testlum.testing.framework.util.WebhookUrlUtil;
import org.springframework.web.util.pattern.PathPattern;

/**
 * Matches the request path against a Spring MVC path pattern: /orders/{id}, /orders/*, /orders/**.
 */
public class PathPatternMatchStrategy implements WebhookMatchStrategy {

    private final PathPattern pattern;

    public PathPatternMatchStrategy(final PathPattern pattern) {
        this.pattern = pattern;
    }

    @Override
    public boolean matches(final InboundRequest request) {
        return pattern.matches(WebhookUrlUtil.toPathContainer(request.getPath()));
    }
}
