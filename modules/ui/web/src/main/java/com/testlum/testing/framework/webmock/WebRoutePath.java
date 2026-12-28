package com.testlum.testing.framework.webmock;

import com.testlum.testing.framework.constant.ExceptionMessage;
import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.model.global_config.WebRoute;
import org.apache.commons.lang3.StringUtils;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Exact paths that a browser requests for a web route of routes.xml.
 */
public final class WebRoutePath {

    private static final Pattern VARIABLE = Pattern.compile("\\{[^{}]+}");
    private static final Pattern NON_ASCII = Pattern.compile("[^\\x00-\\x7F]+");

    private WebRoutePath() {
    }

    public static void checkMatchValue(final WebRoute route, final String matchValue) {
        boolean hasVariable = VARIABLE.matcher(route.getPath()).find();
        if (hasVariable && StringUtils.isBlank(matchValue)) {
            throw new DefaultFrameworkException(ExceptionMessage.WEB_MOCK_MATCH_VALUE_REQUIRED,
                    route.getPath(), route.getAlias());
        }
        if (!hasVariable && StringUtils.isNotBlank(matchValue)) {
            throw new DefaultFrameworkException(ExceptionMessage.WEB_MOCK_MATCH_VALUE_WITHOUT_VARIABLE,
                    route.getPath(), route.getAlias(), matchValue);
        }
    }

    /**
     * Paths of the route with matchValue in place of the {variable}, encoded as in a URL
     */
    public static Set<String> resolve(final WebRoute route, final String matchValue) {
        checkMatchValue(route, matchValue);
        String path = NON_ASCII.matcher(route.getPath()).replaceAll(text ->
                UriUtils.encode(text.group(), StandardCharsets.UTF_8));
        Set<String> paths = new LinkedHashSet<>();
        if (StringUtils.isBlank(matchValue)) {
            paths.add(path);
        } else {
            paths.add(replaceVariable(path, UriUtils.encodePathSegment(matchValue, StandardCharsets.UTF_8)));
            paths.add(replaceVariable(path, encodeUriComponent(matchValue)));
        }
        return paths;
    }

    private static String replaceVariable(final String path, final String value) {
        return VARIABLE.matcher(path).replaceFirst(Matcher.quoteReplacement(value));
    }

    private static String encodeUriComponent(final String value) {
        return UriUtils.encode(value, StandardCharsets.UTF_8)
                .replace("%21", "!")
                .replace("%27", "'")
                .replace("%28", "(")
                .replace("%29", ")")
                .replace("%2A", "*");
    }
}
