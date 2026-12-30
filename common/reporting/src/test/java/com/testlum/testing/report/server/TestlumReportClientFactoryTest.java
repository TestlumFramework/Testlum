package com.testlum.testing.report.server;

import com.testlum.reporting.sdk.client.TestlumReportClient;
import com.testlum.reporting.sdk.exception.BrokerConnectionException;
import com.testlum.reporting.sdk.exception.InvalidApiKeyException;
import com.testlum.reporting.sdk.exception.ProjectMismatchException;
import com.testlum.reporting.sdk.exception.ReportServerUnreachableException;
import com.testlum.testing.model.global_config.RabbitConfig;
import com.testlum.testing.model.global_config.Report;
import com.testlum.testing.model.global_config.TestlumReportServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Answers;
import org.mockito.MockedStatic;

import java.io.IOException;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link TestlumReportClientFactory} verifying that a report server which cannot be
 * reported to never breaks the run.
 */
class TestlumReportClientFactoryTest {

    private final TestlumReportClientFactory factory = new TestlumReportClientFactory();

    static Stream<RuntimeException> serverFailures() {
        return Stream.of(new BrokerConnectionException("localhost", 5672, new IOException("refused")),
                new InvalidApiKeyException(),
                new ProjectMismatchException("demo"),
                new ReportServerUnreachableException("http://localhost:1", new IOException("refused")));
    }

    private static Report report() {
        RabbitConfig rabbit = new RabbitConfig();
        rabbit.setHost("localhost");
        TestlumReportServer server = new TestlumReportServer();
        server.setRabbitConfig(rabbit);
        Report report = new Report();
        report.setTestlumReportServer(server);
        return report;
    }

    private Optional<TestlumReportClient> createWith(final TestlumReportClient.Builder builder) {
        try (MockedStatic<TestlumReportClient> sdk = mockStatic(TestlumReportClient.class)) {
            sdk.when(TestlumReportClient::builder).thenReturn(builder);
            return factory.create(report());
        }
    }

    @ParameterizedTest
    @MethodSource("serverFailures")
    void answersEmptyInsteadOfFailingTheRun(final RuntimeException failure) {
        TestlumReportClient.Builder builder = mock(TestlumReportClient.Builder.class, Answers.RETURNS_SELF);
        when(builder.build()).thenThrow(failure);

        assertEquals(Optional.empty(), createWith(builder));
    }

    @Test
    void answersClientWhenServerAcceptsTheConfiguration() {
        TestlumReportClient client = mock(TestlumReportClient.class);
        TestlumReportClient.Builder builder = mock(TestlumReportClient.Builder.class, Answers.RETURNS_SELF);
        when(builder.build()).thenReturn(client);

        assertSame(client, createWith(builder).orElseThrow());
    }
}
