package com.testlum.testing.framework.interpreter.lib.http;

import com.testlum.testing.framework.exception.ComparisonException;
import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.interpreter.lib.AbstractInterpreter;
import com.testlum.testing.framework.report.CommandResult;
import com.testlum.testing.framework.report.CommandResultHelper;
import com.testlum.testing.framework.util.StringPrettifier;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.Strings;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@RequiredArgsConstructor
public final class HttpValidator {

    public static final String HTTP_CODE_EXPECTED_BUT_WAS = " Http code should be [%s] but was [%s]";
    public static final String HTTP_HEADERS_EXPECTED_BUT_WAS = " Http headers should be [%s]%n but was [%s]";
    public static final String HTTP_BODY_EXPECTED_BUT_WAS = " Http body should be [%s]%n but was [%s]";

    private final List<String> result = new ArrayList<>();

    private final AbstractInterpreter<?> interpreter;
    private final StringPrettifier prettifier;

    private Mismatch lastMismatch;

    public void validateCode(final int expectedCode, final int actualCode) {
        if (expectedCode != actualCode) {
            result.add(String.format(HTTP_CODE_EXPECTED_BUT_WAS, expectedCode, actualCode));
            saveMismatch(String.valueOf(expectedCode), String.valueOf(actualCode));
        }
    }

    public void validateHeaders(final Map<String, String> expectedHeaders, final Map<String, String> actualHeaderMap) {
        if (Objects.nonNull(expectedHeaders)) {
            try {
                expectedHeaders.entrySet().forEach(each -> validateHeader(each, actualHeaderMap));
            } catch (RuntimeException e) {
                processActualHeaderResult(expectedHeaders, actualHeaderMap);
            }
        }
    }

    private void validateHeader(final Map.Entry<String, String> entry,
                                final Map<String, String> actualHeaderMap) {
        String value = actualHeaderMap.get(entry.getKey());
        if (!Strings.CS.equals(entry.getValue(), value)) {
            throw new ComparisonException("Not equal");
        }
    }

    private void processActualHeaderResult(final Map<String, String> expectedHeaders,
                                           final Map<String, String> actualHeaderMap) {
        String expected = interpreter.toString(expectedHeaders);
        String actual = interpreter.toString(actualHeaderMap);
        result.add(String.format(HTTP_HEADERS_EXPECTED_BUT_WAS,
                prettifier.cut(expected), prettifier.cut(actual)));
        saveMismatch(expected, actual);
    }

    private void saveMismatch(final String expected, final String actual) {
        interpreter.save(actual);
        lastMismatch = new Mismatch(expected, actual);
    }

    public void validateBody(final String expectedBody, final String actualBody) {
        validateBody(expectedBody, actualBody, true);
    }

    public void validateBody(final String expectedBody, final String actualBody, final boolean isStrict) {
        try {
            interpreter.newCompare()
                    .withExpected(expectedBody)
                    .withActual(actualBody)
                    .withMode(isStrict)
                    .exec();
        } catch (ComparisonException e) {
            lastMismatch = null;
            result.add(String.format(HTTP_BODY_EXPECTED_BUT_WAS,
                    prettifier.asJsonResult(prettifier.cut(expectedBody)),
                    prettifier.asJsonResult(prettifier.cut(actualBody))));
        }
    }

    /**
     * Fails the step when anything did not match. The step then reports the mismatch that was saved last, so its
     * expected and actual agree with the generated actual file rather than always showing the body.
     */
    public void rethrowOnErrors(final CommandResult commandResult) {
        if (!result.isEmpty()) {
            reportLastMismatch(commandResult);
            throw new DefaultFrameworkException(result);
        }
    }

    private void reportLastMismatch(final CommandResult commandResult) {
        if (lastMismatch != null) {
            commandResult.setExpected(prettifier.asJsonResult(lastMismatch.expected()));
            commandResult.setActual(prettifier.asJsonResult(lastMismatch.actual()));
            commandResult.getMetadata().remove(CommandResultHelper.EXPECTED_SOURCE);
        }
    }

    private record Mismatch(String expected, String actual) {
    }
}
