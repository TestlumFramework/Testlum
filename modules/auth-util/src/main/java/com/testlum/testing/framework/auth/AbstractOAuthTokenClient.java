package com.testlum.testing.framework.auth;

import com.testlum.testing.framework.constant.ExceptionMessage;
import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.util.JacksonService;
import com.testlum.testing.model.global_config.AuthStrategy;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.Map;
import java.util.Set;

public abstract class AbstractOAuthTokenClient<C extends AuthStrategy> {
    //CHECKSTYLE:OFF
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(30);
    private static final int ERROR_DESCRIPTION_LINE_LENGTH = 75;
    private static final String ERROR_DESCRIPTION_INDENT = "  ";
    private static final String ERROR_DESCRIPTION_LINE_SEPARATOR = "\n";

    private final JacksonService jacksonService;
    private final RestClient restClient;

    protected AbstractOAuthTokenClient(final JacksonService jacksonService) {
        this(jacksonService, createRestClient());
    }

    protected AbstractOAuthTokenClient(final JacksonService jacksonService, final RestClient restClient) {
        this.jacksonService = jacksonService;
        this.restClient = restClient;
    }

    protected abstract String providerName();

    protected abstract void validateCredentials(C configuration, String refreshToken);

    protected abstract String tokenEndpoint(C configuration);

    protected abstract MultiValueMap<String, String> createForm(C configuration, String refreshToken);

    protected abstract Set<String> supportedErrorCodes();

    public final OAuthTokenResponse refreshToken(final C configuration, final String refreshToken) {
        validateCredentials(configuration, refreshToken);
        String response = requestToken(configuration, refreshToken);
        return parseTokenResponse(response, configuration.getAlias());
    }

    private static RestClient createRestClient() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(CONNECT_TIMEOUT);
        factory.setReadTimeout(READ_TIMEOUT);
        return RestClient.builder().requestFactory(factory).build();
    }

    private String requestToken(final C configuration, final String refreshToken) {
        try {
            return restClient.post()
                    .uri(tokenEndpoint(configuration))
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(createForm(configuration, refreshToken))
                    .retrieve()
                    .body(String.class);
        } catch (RestClientResponseException exception) {
            String details = extractErrorDetails(exception.getResponseBodyAsString(), exception.getStatusCode().value(),
                    exception.getStatusText());
            throw oauthFailure(configuration.getAlias(), exception.getStatusCode().value(), details);
        } catch (RestClientException exception) {
            throw new DefaultFrameworkException(
                    ExceptionMessage.OAUTH_TOKEN_TRANSPORT_ERROR,
                    providerName(),
                    configuration.getAlias());
        }
    }

    private OAuthTokenResponse parseTokenResponse(final String response, final String alias) {
        Map<?, ?> values = parseResponseObject(response, alias);
        if (values.containsKey("error")) {
            throw oauthFailure(alias, HttpStatus.OK.value(), knownErrorCode(values.get("error")));
        }
        String accessToken = requireString(values, "access_token", alias);
        String tokenType = requireString(values, "token_type", alias);
        if (!"Bearer".equalsIgnoreCase(tokenType)) {
            throw new DefaultFrameworkException(ExceptionMessage.OAUTH_TOKEN_TYPE_INVALID, providerName(), alias);
        }
        return new OAuthTokenResponse(accessToken, "Bearer", requireExpiresIn(values, alias));
    }

    private Map<?, ?> parseResponseObject(final String response, final String alias) {
        if (StringUtils.isBlank(response)) {
            throw new DefaultFrameworkException(ExceptionMessage.OAUTH_TOKEN_RESPONSE_EMPTY, providerName(), alias);
        }
        Object parsed = parseJson(response, alias);
        if (!(parsed instanceof Map<?, ?> values)) {
            throw new DefaultFrameworkException(
                    ExceptionMessage.OAUTH_TOKEN_RESPONSE_NOT_OBJECT, providerName(), alias);
        }
        return values;
    }

    private Object parseJson(final String response, final String alias) {
        try {
            return jacksonService.readValue(response, Object.class);
        } catch (DefaultFrameworkException exception) {
            throw new DefaultFrameworkException(
                    ExceptionMessage.OAUTH_TOKEN_RESPONSE_JSON_INVALID, providerName(), alias);
        }
    }

    private String requireString(final Map<?, ?> values, final String field, final String alias) {
        Object value = values.get(field);
        if (!(value instanceof String text) || StringUtils.isBlank(text)) {
            throw new DefaultFrameworkException(
                    ExceptionMessage.OAUTH_TOKEN_RESPONSE_FIELD_INVALID, providerName(), alias, field);
        }
        return text;
    }

    private long requireExpiresIn(final Map<?, ?> values, final String alias) {
        Object value = values.get("expires_in");
        if (!(value instanceof Integer || value instanceof Long) || ((Number) value).longValue() <= 0) {
            throw new DefaultFrameworkException(ExceptionMessage.OAUTH_TOKEN_EXPIRES_IN_INVALID, providerName(), alias);
        }
        return ((Number) value).longValue();
    }

    private String extractErrorDetails(final String responseBody, final int statusCode, final String statusText) {
        if (StringUtils.isNotBlank(responseBody)) {
            try {
                Object parsed = jacksonService.readValue(responseBody, Object.class);
                if (parsed instanceof Map<?, ?> values) {
                    String errorCode = knownErrorCode(values.get("error"));
                    Object rawDescription = values.get("error_description");
                    if (rawDescription instanceof String description && StringUtils.isNotBlank(description)) {
                        return "(" + errorCode + ")" + ERROR_DESCRIPTION_LINE_SEPARATOR
                                + formatErrorDescription(description);
                    }
                    if (!"unknown_error".equals(errorCode)) {
                        return "(" + errorCode + ")";
                    }
                }
            } catch (DefaultFrameworkException ignored) {
                return fallbackErrorDetails(statusCode, statusText);
            }
        }
        return fallbackErrorDetails(statusCode, statusText);
    }

    private String fallbackErrorDetails(final int statusCode, final String statusText) {
        return "(" + StringUtils.defaultIfBlank(statusText, String.valueOf(statusCode)) + ")";
    }

    private String formatErrorDescription(final String description) {
        String normalized = description.replaceAll("\\s+", " ").trim();
        StringBuilder formatted = new StringBuilder();
        for (String sentence : normalized.split("(?<=[.!?])\\s+")) {
            if (!formatted.isEmpty()) {
                formatted.append(ERROR_DESCRIPTION_LINE_SEPARATOR);
            }
            appendWrappedSentence(formatted, sentence);
        }
        return formatted.toString();
    }

    private void appendWrappedSentence(final StringBuilder formatted, final String sentence) {
        String[] words = sentence.split(" ");
        int lineLength = 0;
        formatted.append(ERROR_DESCRIPTION_INDENT);
        for (String word : words) {
            if (lineLength > 0 && lineLength + 1 + word.length() > ERROR_DESCRIPTION_LINE_LENGTH) {
                formatted.append(ERROR_DESCRIPTION_LINE_SEPARATOR).append(ERROR_DESCRIPTION_INDENT);
                lineLength = 0;
            } else if (lineLength > 0) {
                formatted.append(' ');
                lineLength++;
            }
            formatted.append(word);
            lineLength += word.length();
        }
    }

    private String knownErrorCode(final Object error) {
        return error instanceof String code && supportedErrorCodes().contains(code) ? code : "unknown_error";
    }

    // CHECKSTYLE:ON
    private DefaultFrameworkException oauthFailure(final String alias, final int status, final String errorDetails) {
        return new DefaultFrameworkException(
                ExceptionMessage.OAUTH_TOKEN_REQUEST_FAILED, providerName(), alias, status, errorDetails);
    }
}
