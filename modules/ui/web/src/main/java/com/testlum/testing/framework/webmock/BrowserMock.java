package com.testlum.testing.framework.webmock;

import com.testlum.testing.framework.mock.MockedResponse;
import com.testlum.testing.model.global_config.WebRoute;
import lombok.AccessLevel;
import lombok.Getter;

import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Response to the browser requests of one web route.
 */
@Getter
public final class BrowserMock {

    private final String alias;
    private final String method;
    private final Set<String> paths;
    private final MockedResponse response;
    @Getter(AccessLevel.NONE)
    private final AtomicInteger hits = new AtomicInteger();

    public BrowserMock(final WebRoute route, final String matchValue, final MockedResponse response) {
        this.alias = route.getAlias();
        this.method = Objects.isNull(route.getMethod()) ? null : route.getMethod().value();
        this.paths = WebRoutePath.resolve(route, matchValue);
        this.response = response;
    }

    public boolean matches(final String requestMethod, final String requestPath) {
        return (matchesAnyMethod() || method.equalsIgnoreCase(requestMethod)) && paths.contains(requestPath);
    }

    public boolean matchesAnyMethod() {
        return method == null;
    }

    public String getPath() {
        return paths.iterator().next();
    }

    public void hit() {
        hits.incrementAndGet();
    }

    public int getHits() {
        return hits.get();
    }

    @Override
    public String toString() {
        return "'" + alias + "' [" + (matchesAnyMethod() ? "" : method + " ") + getPath() + "]";
    }
}
