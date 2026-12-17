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
 * Routes of the httpServerRoutes integration, of all enabled environments.
 */
public class WebhookIntegrationRegistry {

    private final Map<String, WebhookEndpoint> byAliasAndEnv = new ConcurrentHashMap<>();
    private final List<WebhookEndpoint> endpoints = new CopyOnWriteArrayList<>();

    public synchronized void register(final String env, final String alias, final WebhookEndpoint endpoint) {
        WebhookEndpoint route = findRoute(endpoint.getRoutingKey()).orElse(null);
        if (route == null) {
            endpoints.add(endpoint);
            route = endpoint;
        } else if (!route.sameSettingsAs(endpoint)) {
            throw duplicateIntegrationException(env, alias, endpoint);
        }
        byAliasAndEnv.put(key(alias, env), route);
    }

    private DefaultFrameworkException duplicateIntegrationException(final String env, final String alias,
                                                                    final WebhookEndpoint endpoint) {
        return new DefaultFrameworkException(
                String.format("Route '%s' (env '%s') uses path %s, which another route already uses "
                        + "with different settings. Routes sharing a path must have the same matcher "
                        + "and the same names of path variables",
                        alias, env, endpoint.getPath()));
    }

    public Optional<WebhookEndpoint> find(final String alias, final String env) {
        return Optional.ofNullable(byAliasAndEnv.get(key(alias, env)));
    }

    public WebhookEndpoint require(final String alias, final String env) {
        return find(alias, env).orElseThrow(() -> new DefaultFrameworkException(String.format(
                "No enabled route with alias '%s' in <httpServerRoutes> for environment '%s'",
                alias, env)));
    }

    public Optional<WebhookEndpoint> findByRequestPath(final String requestPath) {
        return endpoints.stream()
                .filter(e -> e.matchesPath(requestPath))
                .min(Comparator.comparing(WebhookEndpoint::getPathPattern, PathPattern.SPECIFICITY_COMPARATOR));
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
