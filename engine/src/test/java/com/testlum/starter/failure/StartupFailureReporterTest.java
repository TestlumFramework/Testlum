package com.testlum.starter.failure;

import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.exception.DriverCreationException;
import com.testlum.testing.framework.xml.XSDException;
import com.testlum.testing.framework.xml.XsdIssue;
import com.testlum.testing.framework.xml.XsdSeverity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.BeanCreationException;
import org.xml.sax.SAXParseException;

import java.io.File;
import java.net.ConnectException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Configuration files are validated before the invalid scenarios table exists, so their schema failures surface
 * here instead. The report has to name the file and stay readable.
 */
class StartupFailureReporterTest {

    private static final File CONFIG = new File("/demo/resources/global-config.xml");

    private static final String HEADLINE = "Testlum failed to start";
    private static final String HINT = "Run with --stacktrace to see the full stack trace";
    private static final String OWN_MESSAGE = "Report server is enabled, but its broker is unreachable";
    private static final String FORMATTED = "Chrome driver could not be created";

    @AfterEach
    void forgetTheRequest() {
        StartupFailureReporter.showStacktraces(false);
    }

    @Test
    void schemaFailureIsReportedWithItsFileAndTranslatedMessage() {
        String report = reportOf(schemaFailure());
        assertTrue(report.contains(CONFIG.getPath()), report);
        assertTrue(report.contains("<environmentz> cannot be used here. Allowed: environments"), report);
    }

    /**
     * The translated message already says which file, which line and what to write instead; a Xerces stacktrace
     * under it would only bury that.
     */
    @Test
    void schemaFailureIsReportedWithoutAStacktrace() {
        String report = reportOf(schemaFailure());
        assertFalse(report.contains("Full stacktrace:"), report);
        assertFalse(report.contains("cvc-"), report);
    }

    /**
     * A stacktrace means nothing to the person who wrote the scenarios, so it is replaced by the chain of
     * causes and a hint on how to get it.
     */
    @Test
    void otherFailuresAreExplainedByTheirCausesWithoutAStacktrace() {
        String report = reportOf(wrappedFailure());
        assertTrue(report.contains(OWN_MESSAGE + System.lineSeparator() + "Caused by: Connection refused"), report);
        assertFalse(report.contains("Error creating bean"), report);
        assertFalse(report.contains("Full stacktrace:"), report);
        assertTrue(report.contains(HINT), report);
    }

    @Test
    void theStacktraceIsPrintedOnRequest() {
        StartupFailureReporter.showStacktraces(true);
        String report = reportOf(wrappedFailure());
        assertTrue(report.contains("Full stacktrace:"), report);
        assertTrue(report.contains("Error creating bean"), report);
        assertFalse(report.contains(HINT), report);
    }

    /**
     * An unexpected failure may never happen again, so its stacktrace cannot wait for a second run.
     */
    @Test
    void theStacktraceIsPrintedRegardlessOfTheRequestWhenTheModeDemandsIt() {
        String report = StartupFailureReporter.constructReport(HEADLINE, wrappedFailure(), StacktraceMode.ALWAYS);
        assertTrue(report.contains("Full stacktrace:"), report);
        assertFalse(report.contains(HINT), report);
    }

    @Test
    void aSchemaFailureNeverGetsAStacktraceOrAHint() {
        StartupFailureReporter.showStacktraces(true);
        String report = reportOf(schemaFailure());
        assertFalse(report.contains("Full stacktrace:"), report);
        assertFalse(report.contains(HINT), report);
    }

    @Test
    void aFormattedFailureKeepsItsDescriptionAndGetsNoHint() {
        String report = reportOf(formattedFailure());
        assertTrue(report.contains(FORMATTED), report);
        assertFalse(report.contains("Caused by:"), report);
        assertFalse(report.contains(HINT), report);
    }

    @Test
    void aFormattedFailureGetsItsStacktraceOnRequest() {
        StartupFailureReporter.showStacktraces(true);
        String report = reportOf(formattedFailure());
        assertTrue(report.contains("Full stacktrace:"), report);
    }

    @Test
    void aReportedFailureIsRemembered() {
        RuntimeException failure = new IllegalStateException("boom");
        StartupFailureReporter.report(HEADLINE, failure);
        assertTrue(StartupFailureReporter.wasReported(failure));
    }

    private static String reportOf(final Throwable failure) {
        return StartupFailureReporter.constructReport(HEADLINE, failure, StacktraceMode.ON_REQUEST);
    }

    private static Throwable formattedFailure() {
        return new DriverCreationException(FORMATTED, false, new IllegalStateException("boom"));
    }

    private static Throwable wrappedFailure() {
        Throwable own = new DefaultFrameworkException(OWN_MESSAGE, new ConnectException("Connection refused"));
        return new BeanCreationException("Error creating bean with name 'reportingService'", own);
    }

    private static XSDException schemaFailure() {
        XsdIssue issue = XsdIssue.of(XsdSeverity.ERROR, new SAXParseException(
                "cvc-complex-type.2.4.a: Invalid content was found starting with element "
                        + "'\"urn:global-config\":environmentz'. One of '{\"urn:global-config\":environments}' "
                        + "is expected.", null, null, 27, 5));
        return new XSDException(CONFIG, List.of(issue));
    }
}
