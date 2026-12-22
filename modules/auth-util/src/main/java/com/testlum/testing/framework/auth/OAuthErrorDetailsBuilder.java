package com.testlum.testing.framework.auth;

import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.util.JacksonService;
import org.apache.commons.lang3.StringUtils;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

public class OAuthErrorDetailsBuilder {
    private static final int DESCRIPTION_LINE_LENGTH = 75;
    private static final String DESCRIPTION_INDENT = "  ";
    private static final String LINE_SEPARATOR = "\n";
    private static final String UNKNOWN_ERROR = "unknown_error";

    private final JacksonService jacksonService;
    private final Set<String> supportedErrorCodes;

    public OAuthErrorDetailsBuilder(final JacksonService jacksonService, final Set<String> supportedErrorCodes) {
        this.jacksonService = jacksonService;
        this.supportedErrorCodes = supportedErrorCodes;
    }

    public String build(final String responseBody, final int statusCode, final String statusText) {
        return extractResponseDetails(responseBody)
                .orElseGet(() -> fallbackDetails(statusCode, statusText));
    }

    private Optional<String> extractResponseDetails(final String responseBody) {
        if (StringUtils.isBlank(responseBody)) {
            return Optional.empty();
        }
        try {
            return parseResponseDetails(responseBody);
        } catch (DefaultFrameworkException ignored) {
            return Optional.empty();
        }
    }

    private Optional<String> parseResponseDetails(final String responseBody) {
        Object parsed = jacksonService.readValue(responseBody, Object.class);
        return parsed instanceof Map<?, ?> values ? formatDetails(values) : Optional.empty();
    }

    private Optional<String> formatDetails(final Map<?, ?> values) {
        String errorCode = knownErrorCode(values.get("error"), supportedErrorCodes);
        String description = getDescription(values.get("error_description"));
        if (description != null) {
            return Optional.of("(" + errorCode + ")" + LINE_SEPARATOR + formatDescription(description));
        }
        return knownErrorCodeDetails(errorCode);
    }

    private String getDescription(final Object rawDescription) {
        return rawDescription instanceof String description && StringUtils.isNotBlank(description)
                ? description : null;
    }

    private Optional<String> knownErrorCodeDetails(final String errorCode) {
        return UNKNOWN_ERROR.equals(errorCode) ? Optional.empty() : Optional.of("(" + errorCode + ")");
    }

    static String knownErrorCode(final Object error, final Set<String> supportedErrorCodes) {
        return error instanceof String code && supportedErrorCodes.contains(code) ? code : UNKNOWN_ERROR;
    }

    private String fallbackDetails(final int statusCode, final String statusText) {
        return "(" + StringUtils.defaultIfBlank(statusText, String.valueOf(statusCode)) + ")";
    }

    private String formatDescription(final String description) {
        String normalized = description.replaceAll("\\s+", " ").trim();
        StringBuilder formatted = new StringBuilder();
        for (String sentence : normalized.split("(?<=[.!?])\\s+")) {
            if (!formatted.isEmpty()) {
                formatted.append(LINE_SEPARATOR);
            }
            appendWrappedSentence(formatted, sentence);
        }
        return formatted.toString();
    }

    private void appendWrappedSentence(final StringBuilder formatted, final String sentence) {
        String[] words = sentence.split(" ");
        int lineLength = 0;
        formatted.append(DESCRIPTION_INDENT);
        for (String word : words) {
            lineLength = appendWord(formatted, word, lineLength);
        }
    }

    private int appendWord(final StringBuilder formatted, final String word, final int currentLineLength) {
        int lineLength = currentLineLength;
        if (shouldWrapLine(lineLength, word)) {
            formatted.append(LINE_SEPARATOR).append(DESCRIPTION_INDENT);
            lineLength = 0;
        } else if (lineLength > 0) {
            formatted.append(' ');
            lineLength++;
        }
        formatted.append(word);
        return lineLength + word.length();
    }

    private boolean shouldWrapLine(final int lineLength, final String word) {
        return lineLength > 0 && lineLength + 1 + word.length() > DESCRIPTION_LINE_LENGTH;
    }
}
