package com.testlum.testing.framework.util;

import org.springframework.http.server.PathContainer;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;
import org.springframework.web.util.pattern.PatternParseException;

public class WebhookUrlUtil {

    private static final PathContainer.Options PATH_OPTIONS = PathContainer.Options.create('/', false);
    private static final PathPatternParser PATTERN_PARSER = createPatternParser();

    /**
     * Leading slash, no trailing slash (except the root path).
     */
    public static String normalizePath(final String path) {
        if (path == null || path.isEmpty()) {
            return "/";
        }
        String normalized = path.startsWith("/") ? path : "/" + path;
        while (normalized.length() > 1 && normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }

    /**
     * Parses a Spring MVC path pattern: /hooks/{id}, /hooks/*, /hooks/**.
     */
    public static PathPattern parsePathPattern(final String path) {
        return PATTERN_PARSER.parse(path);
    }

    /**
     * A request path in the form path patterns are matched against.
     */
    public static PathContainer toPathContainer(final String requestPath) {
        return PathContainer.parsePath(normalizePath(requestPath), PATH_OPTIONS);
    }

    private static PathPatternParser createPatternParser() {
        PathPatternParser parser = new PathPatternParser();
        parser.setPathOptions(PATH_OPTIONS);
        return parser;
    }
}
