package com.testlum.testing.framework.webhook;

import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.util.WebhookUrlUtil;
import lombok.Getter;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.server.PathContainer;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;
import org.springframework.web.util.pattern.PatternParseException;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Requests to the inbound HTTP server that an http route of routes.xml receives.
 * <p>
 * The path is a Spring MVC path pattern. Without a method, requests with any method match.
 */
@Getter
public final class WebhookEndpoint {

    private static final PathContainer.Options PATH_OPTIONS = PathContainer.Options.create('/', false);
    private static final PathPatternParser PATTERN_PARSER = createPatternParser();
    private static final Pattern PATH_VARIABLE = Pattern.compile("\\{(\\*?)([^/{}:]+)(:(?:[^{}]|\\{[^{}]*})*)?}");
    private static final String ANY_METHOD = "*";
    private static final int CATCH_ALL = 1;
    private static final int VARIABLE_NAME = 2;
    private static final int REGEX = 3;

    private final String method;
    private final String path;
    private final WebhookMatcherType matcherType;
    private final String matcherKey;
    private final PathPattern pathPattern;

    /**
     * Method and path with the names of its variables erased.
     * <p>
     * For example, GET /orders/{}, GET /orders/{:\d+}, * /orders/{*} - two endpoints with the same key
     * are the same route.
     */
    private final String routingKey;
    private final Set<String> pathVariables;

    public WebhookEndpoint(final String method,
                           final String path,
                           final WebhookMatcherType matcherType,
                           final String matcherKey) {
        this.method = StringUtils.isBlank(method) ? null : method.trim().toUpperCase(Locale.ROOT);
        this.path = WebhookUrlUtil.normalizePath(Objects.requireNonNull(path, "path").trim());
        this.matcherType = matcherType == null ? WebhookMatcherType.NONE : matcherType;
        this.matcherKey = matcherKey;
        this.pathPattern = parsePattern(this.path);
        this.pathVariables = findPathVariables(this.path);
        this.routingKey = Objects.toString(this.method, ANY_METHOD) + " " + eraseVariableNames(this.path);
        if (this.matcherType == WebhookMatcherType.PATH_VAR && !pathVariables.contains(matcherKey)) {
            throw cannotMatchPathException(matcherKey);
        }
    }

    private DefaultFrameworkException cannotMatchPathException(final String matcherKey) {
        return new DefaultFrameworkException(
                String.format("Route matcher byPathVar '%s' is not a {variable} of the route path '%s'",
                        matcherKey, path));
    }

    public boolean matches(final String requestMethod, final String requestPath) {
        return matchesMethod(requestMethod) && matchesPath(requestPath);
    }

    public boolean matchesAnyMethod() {
        return method == null;
    }

    private boolean matchesMethod(final String requestMethod) {
        return method == null || method.equalsIgnoreCase(requestMethod);
    }

    public boolean matchesPath(final String requestPath) {
        return pathPattern.matches(toPathContainer(requestPath));
    }

    /**
     * Values of the path variables in #requestPath, or an empty map if this endpoint doesn't match it.
     */
    public Map<String, String> extractPathVariables(final String requestPath) {
        PathPattern.PathMatchInfo matchInfo = pathPattern.matchAndExtract(toPathContainer(requestPath));
        return matchInfo == null ? Map.of() : matchInfo.getUriVariables();
    }

    /**
     * Whether both endpoints can share one route on the server without changing behavior.
     */
    public boolean sameSettingsAs(final WebhookEndpoint other) {
        return Objects.equals(method, other.method)
                && path.equals(other.path)
                && matcherType == other.matcherType
                && Objects.equals(matcherKey, other.matcherKey);
    }

    private static PathContainer toPathContainer(final String requestPath) {
        return PathContainer.parsePath(WebhookUrlUtil.normalizePath(requestPath), PATH_OPTIONS);
    }

    private static PathPatternParser createPatternParser() {
        PathPatternParser parser = new PathPatternParser();
        parser.setPathOptions(PATH_OPTIONS);
        return parser;
    }

    private static PathPattern parsePattern(final String path) {
        try {
            return PATTERN_PARSER.parse(path);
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
        return method == null ? path : method + " " + path;
    }
}
