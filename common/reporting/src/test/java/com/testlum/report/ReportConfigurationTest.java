package com.testlum.report;

import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.model.global_config.GlobalTestConfiguration;
import com.testlum.testing.model.global_config.HtmlReport;
import com.testlum.testing.model.global_config.Report;
import com.testlum.testing.model.global_config.TestRailReport;
import com.testlum.testing.model.global_config.TestlumReportServer;
import com.testlum.testing.report.GlobalScenarioStatCollector;
import com.testlum.testing.report.ReportConfiguration;
import com.testlum.testing.report.ReportingService;
import com.testlum.testing.report.ScenarioResult;
import com.testlum.testing.report.extentreports.ExtentHtmlReportListener;
import com.testlum.testing.report.results.RunDescriptor;
import com.testlum.testing.report.results.RunResults;
import com.testlum.testing.report.server.ScenarioReportMapper;
import com.testlum.testing.report.server.TestlumServerReportListener;
import com.testlum.testing.report.testrail.TestRailReportListener;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link ReportConfiguration} verifying that only the enabled report listeners are created.
 */
@ExtendWith(MockitoExtension.class)
class ReportConfigurationTest {

    private final ReportConfiguration reportConfiguration = new ReportConfiguration();

    @Mock
    private GlobalTestConfiguration globalTestConfiguration;
    @Mock
    private ObjectProvider<ExtentHtmlReportListener> htmlProvider;
    @Mock
    private ObjectProvider<TestlumServerReportListener> serverProvider;
    @Mock
    private ObjectProvider<TestRailReportListener> testRailProvider;
    @Mock
    private ExtentHtmlReportListener htmlListener;
    @Mock
    private TestlumServerReportListener serverListener;
    @Mock
    private TestRailReportListener testRailListener;

    private static Report report(final boolean htmlEnabled, final TestlumReportServer server) {
        final HtmlReport html = new HtmlReport();
        html.setEnabled(htmlEnabled);
        final Report report = new Report();
        report.setProjectName("TestProject");
        report.setHtmlReport(html);
        report.setTestlumReportServer(server);
        return report;
    }

    private static TestlumReportServer server(final Boolean enabled) {
        final TestlumReportServer server = new TestlumReportServer();
        server.setEnabled(enabled);
        return server;
    }

    private ReportingService reportingService() {
        return reportConfiguration.reportingService(globalTestConfiguration, htmlProvider, serverProvider,
                testRailProvider, new ScenarioReportMapper());
    }

    private static ScenarioResult scenarioResult() {
        final ScenarioResult result = new ScenarioResult();
        result.setId(1);
        result.setSuccess(true);
        return result;
    }

    @AfterEach
    void closeResults() {
        RunResults.close();
    }

    private static TestRailReport testRail(final boolean enabled) {
        final TestRailReport testRail = new TestRailReport();
        testRail.setEnabled(enabled);
        return testRail;
    }

    @Test
    void createsNoListenerWithoutReportSection() {
        when(globalTestConfiguration.getReport()).thenReturn(null);

        reportingService().onRunStart();

        verify(htmlProvider, never()).getObject();
        verify(serverProvider, never()).getObject();
        verify(testRailProvider, never()).getObject();
    }

    @Test
    void createsOnlyHtmlListenerWhenServerIsAbsent() {
        when(globalTestConfiguration.getReport()).thenReturn(report(true, null));
        when(htmlProvider.getObject()).thenReturn(htmlListener);

        reportingService().onRunStart();

        verify(htmlListener).onRunStart();
        verify(serverProvider, never()).getObject();
    }

    @Test
    void createsBothListenersWhenBothAreEnabled() {
        when(globalTestConfiguration.getReport()).thenReturn(report(true, server(null)));
        when(htmlProvider.getObject()).thenReturn(htmlListener);
        when(serverProvider.getObject()).thenReturn(serverListener);

        reportingService().onRunStart();

        verify(htmlListener).onRunStart();
        verify(serverListener).onRunStart();
    }

    @Test
    void skipsDisabledListeners() {
        when(globalTestConfiguration.getReport()).thenReturn(report(false, server(false)));

        reportingService().onRunStart();

        verify(htmlProvider, never()).getObject();
        verify(serverProvider, never()).getObject();
    }

    @Test
    void createsTestRailListenerWhenTestRailIsEnabled() {
        final Report report = report(false, null);
        report.setTestRail(testRail(true));
        when(globalTestConfiguration.getReport()).thenReturn(report);
        when(testRailProvider.getObject()).thenReturn(testRailListener);
        final GlobalScenarioStatCollector collector = new GlobalScenarioStatCollector();

        reportingService().onRunFinished(collector);

        verify(testRailListener).onRunFinished(collector);
        verify(htmlProvider, never()).getObject();
        verify(serverProvider, never()).getObject();
    }

    @Test
    void skipsDisabledTestRailListener() {
        final Report report = report(true, null);
        report.setTestRail(testRail(false));
        when(globalTestConfiguration.getReport()).thenReturn(report);
        when(htmlProvider.getObject()).thenReturn(htmlListener);

        reportingService().onRunStart();

        verify(testRailProvider, never()).getObject();
    }

    @Test
    void failsFastWhenServerListenerCannotBeCreated() {
        when(globalTestConfiguration.getReport()).thenReturn(report(false, server(true)));
        when(serverProvider.getObject()).thenThrow(new DefaultFrameworkException("broker unreachable"));

        assertThrows(DefaultFrameworkException.class,
                () -> reportingService());
    }

    @Test
    void writesJsonResultsWithoutReportSectionWhenResultsFolderIsOpen(@TempDir final Path folder) {
        when(globalTestConfiguration.getReport()).thenReturn(null);
        RunResults.open(folder.toString(), new RunDescriptor("/project", "global-config.xml", null, 1L));

        reportingService().onScenarioFinished(scenarioResult());

        assertTrue(Files.exists(folder.resolve("scenario-1.json")));
    }

    @Test
    void writesNoJsonResultsWithoutResultsFolder(@TempDir final Path folder) {
        when(globalTestConfiguration.getReport()).thenReturn(null);

        reportingService().onScenarioFinished(scenarioResult());

        assertFalse(Files.exists(folder.resolve("scenario-1.json")));
    }
}
