package com.testlum.testing.framework.webhook;

import com.testlum.testing.framework.exception.DefaultFrameworkException;
import org.springframework.web.util.pattern.PathPattern;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Http routes of routes.xml of all enabled environments.
 */
public class HttpRouteRegistry {

    private static final Comparator<WebhookEndpoint> MOST_SPECIFIC_FIRST =
            Comparator.comparing(WebhookEndpoint::getPathPattern, PathPattern.SPECIFICITY_COMPARATOR)
                    .thenComparing(WebhookEndpoint::matchesAnyMethod);

    private final Map<String, WebhookEndpoint> byAliasAndEnv = new ConcurrentHashMap<>();
    private final List<WebhookEndpoint> endpoints = new CopyOnWriteArrayList<>();

    public synchronized void register(final String env, final String alias, final WebhookEndpoint endpoint) {
        WebhookEndpoint route = findRoute(endpoint.getRoutingKey()).orElse(null);
        if (route == null) {
            endpoints.add(endpoint);
            route = endpoint;
        } else if (!route.sameSettingsAs(endpoint)) {
            throw duplicateRouteException(env, alias, endpoint);
        }
        byAliasAndEnv.put(key(alias, env), route);
    }

    private DefaultFrameworkException duplicateRouteException(final String env, final String alias,
                                                              final WebhookEndpoint endpoint) {
        return new DefaultFrameworkException(
                String.format("Http route '%s' (env '%s') receives %s, which another http route already receives "
                        + "with other settings. Http routes with the same method and path must have the same "
                        + "matcher and the same names of path variables",
                        alias, env, endpoint));
    }

    public Optional<WebhookEndpoint> find(final String alias, final String env) {
        return Optional.ofNullable(byAliasAndEnv.get(key(alias, env)));
    }

    public WebhookEndpoint require(final String alias, final String env) {
        return find(alias, env).orElseThrow(() -> new DefaultFrameworkException(String.format(
                "Http route with alias '%s' is not configured or not enabled in routes.xml of environment '%s'",
                alias, env)));
    }

    public Optional<WebhookEndpoint> findByRequest(final String requestMethod, final String requestPath) {
        return endpoints.stream()
                .filter(e -> e.matches(requestMethod, requestPath))
                .min(MOST_SPECIFIC_FIRST);
    }

    public List<WebhookEndpoint> getEndpoints() {
        return new ArrayList<>(endpoints);
    }

    private Optional<WebhookEndpoint> findRoute(final String routingKey) {
        return endpoints.stream().filter(e -> e.getRoutingKey().equals(routingKey)).findFirst();
    }

    private static String key(final String alias, final String env) {
        return alias + "@" + env;
    }
}
