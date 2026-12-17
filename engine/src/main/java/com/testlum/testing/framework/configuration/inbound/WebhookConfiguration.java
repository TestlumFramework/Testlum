package com.testlum.testing.framework.configuration.inbound;

import com.testlum.testing.framework.EnvToRoutesMap;
import com.testlum.testing.framework.webhook.HttpRouteRegistry;
import com.testlum.testing.framework.webhook.WebhookBuffer;
import com.testlum.testing.framework.webhook.WebhookEndpoint;
import com.testlum.testing.framework.webhook.WebhookMatcherType;
import com.testlum.testing.framework.webhook.mock.HttpMockRegistry;
import com.testlum.testing.model.global_config.HttpRoute;
import com.testlum.testing.model.global_config.Matcher;
import com.testlum.testing.model.global_config.Route;
import com.testlum.testing.model.global_config.Routes;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Objects;
import java.util.stream.Stream;

@Configuration
public class WebhookConfiguration {

    private static final int MAX_BUFFERED_PER_ENDPOINT = 100;

    @Bean
    public WebhookBuffer webhookBuffer() {
        return new WebhookBuffer(MAX_BUFFERED_PER_ENDPOINT);
    }

    @Bean
    public HttpMockRegistry httpMockRegistry() {
        return new HttpMockRegistry();
    }

    @Bean
    public HttpRouteRegistry httpRouteRegistry(final EnvToRoutesMap envToRoutes) {
        HttpRouteRegistry registry = new HttpRouteRegistry();
        envToRoutes.forEach((env, routes) -> registerHttpRoutes(registry, env, routes));
        return registry;
    }

    private void registerHttpRoutes(final HttpRouteRegistry registry, final String env, final Routes routes) {
        if (Objects.isNull(routes) || Objects.isNull(routes.getHttp())) {
            return;
        }
        routes.getHttp().getRoute().stream()
                .filter(Route::isEnabled)
                .forEach(route -> registry.register(env, route.getAlias(), toEndpoint(route)));
    }

    private WebhookEndpoint toEndpoint(final HttpRoute route) {
        MatcherRule rule = resolveRule(route.getMatcher());
        String method = Objects.isNull(route.getMethod()) ? null : route.getMethod().value();
        return new WebhookEndpoint(method, route.getPath(), rule.type(), rule.key());
    }

    private static MatcherRule resolveRule(final Matcher matcher) {
        if (matcher == null) {
            return MatcherRule.NONE;
        }
        return Stream.of(
                new MatcherRule(WebhookMatcherType.HEADER, matcher.getByHeader()),
                new MatcherRule(WebhookMatcherType.QUERY_PARAM, matcher.getByQueryParam()),
                new MatcherRule(WebhookMatcherType.BODY_KEY, matcher.getByBodyKey()),
                new MatcherRule(WebhookMatcherType.PATH_VAR, matcher.getByPathVar()))
           .filter(rule -> rule.key != null)
           .findFirst()
           .orElse(MatcherRule.NONE);
    }

    private record MatcherRule(WebhookMatcherType type, String key) {
        static final MatcherRule NONE = new MatcherRule(WebhookMatcherType.NONE, null);
    }
}
