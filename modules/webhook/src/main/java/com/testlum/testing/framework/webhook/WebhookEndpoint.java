package com.testlum.testing.framework.webhook;

import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.util.WebhookUrlUtil;
import lombok.Getter;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PatternParseException;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * A path on the inbound HTTP server, built from a route of the httpServerRoutes integration.
 * <p>
 * The path is a Spring MVC path pattern.
 */
@Getter
public final class WebhookEndpoint {

    private static final Pattern PATH_VARIABLE = Pattern.compile("\\{(\\*?)([^/{}:]+)(:(?:[^{}]|\\{[^{}]*})*)?}");
    private static final int CATCH_ALL = 1;
    private static final int VARIABLE_NAME = 2;
    private static final int REGEX = 3;

    private final String path;
    private final WebhookMatcherType matcherType;
    private final String matcherKey;
    private final PathPattern pathPattern;

    /**
     * Path with the names of its variables erased.
     * <p>
     * For example, /orders/{}, /orders/{:\d+}, /orders/{*} - two endpoints with the same key are the same route.
     */
    private final String routingKey;
    private final Set<String> pathVariables;

    public WebhookEndpoint(final String path,
                           final WebhookMatcherType matcherType,
                           final String matcherKey) {
        this.path = WebhookUrlUtil.normalizePath(path);
        this.matcherType = matcherType == null ? WebhookMatcherType.NONE : matcherType;
        this.matcherKey = matcherKey;
        this.pathPattern = parsePattern(this.path);
        this.pathVariables = findPathVariables(this.path);
        this.routingKey = eraseVariableNames(this.path);
        if (this.matcherType == WebhookMatcherType.PATH_VAR && !pathVariables.contains(matcherKey)) {
            throw cannotMatchPathException(matcherKey);
        }
    }

    private DefaultFrameworkException cannotMatchPathException(final String matcherKey) {
        return new DefaultFrameworkException(
                String.format("Route matcher byPathVar '%s' is not a {variable} in the route path '%s'",
                        matcherKey, path));
    }

    public boolean matchesPath(final String requestPath) {
        return pathPattern.matches(WebhookUrlUtil.toPathContainer(requestPath));
    }

    /**
     * Values of the path variables in #requestPath, or an empty map if this endpoint doesn't match it.
     */
    public Map<String, String> extractPathVariables(final String requestPath) {
        PathPattern.PathMatchInfo matchInfo = pathPattern.matchAndExtract(WebhookUrlUtil.toPathContainer(requestPath));
        return matchInfo == null ? Map.of() : matchInfo.getUriVariables();
    }

    /**
     * Whether both endpoints can share one route on the server without changing behavior.
     */
    public boolean sameSettingsAs(final WebhookEndpoint other) {
        return path.equals(other.path)
                && matcherType == other.matcherType
                && Objects.equals(matcherKey, other.matcherKey);
    }

    private static PathPattern parsePattern(final String path) {
        try {
            return WebhookUrlUtil.parsePathPattern(path);
        } catch (PatternParseException e) {
            throw new DefaultFrameworkException(String.format(
                    "Route path '%s' is not a valid path pattern: %s", path, e.getMessage()), e);
        }
    }

    private static Set<String> findPathVariables(final String path) {
        return PATH_VARIABLE.matcher(path).results()
                .map(variable -> variable.group(VARIABLE_NAME))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private static String eraseVariableNames(final String path) {
        return PATH_VARIABLE.matcher(path).replaceAll(variable -> Matcher.quoteReplacement(
                "{" + variable.group(CATCH_ALL) + Objects.toString(variable.group(REGEX), "") + "}"));
    }

    @Override
    public String toString() {
        return path;
    }
}
