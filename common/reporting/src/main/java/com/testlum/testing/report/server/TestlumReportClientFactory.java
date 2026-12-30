package com.testlum.testing.report.server;

import com.testlum.reporting.sdk.client.TestlumReportClient;
import com.testlum.reporting.sdk.exception.BrokerConnectionException;
import com.testlum.reporting.sdk.exception.InvalidApiKeyException;
import com.testlum.reporting.sdk.exception.ProjectMismatchException;
import com.testlum.reporting.sdk.exception.ReportServerUnreachableException;
import com.testlum.testing.framework.constant.ExceptionMessage;
import com.testlum.testing.model.global_config.RabbitConfig;
import com.testlum.testing.model.global_config.Report;
import com.testlum.testing.model.global_config.TestlumReportServer;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Connects to the Testlum report server described in the report configuration. The report server must
 * never stand in the way of a test run, so a server that cannot be reported to is logged and answered
 * with an empty result instead of an exception.
 */
@Slf4j
@Component
public class TestlumReportClientFactory {

    public Optional<TestlumReportClient> create(final Report report) {
        try {
            return Optional.of(builderFor(report).build());
        } catch (BrokerConnectionException e) {
            return unavailable(ExceptionMessage.REPORT_SERVER_UNREACHABLE, e.getMessage());
        } catch (InvalidApiKeyException e) {
            return unavailable(ExceptionMessage.REPORT_SERVER_INVALID_API_KEY);
        } catch (ProjectMismatchException e) {
            return unavailable(ExceptionMessage.REPORT_SERVER_PROJECT_MISMATCH, e.getProjectName());
        } catch (ReportServerUnreachableException e) {
            return unavailable(ExceptionMessage.REPORT_SERVER_URL_UNREACHABLE, e.getReportingUrl());
        }
    }

    private Optional<TestlumReportClient> unavailable(final String message, final Object... args) {
        log.error(String.format(message, args));
        return Optional.empty();
    }

    private TestlumReportClient.Builder builderFor(final Report report) {
        TestlumReportServer server = report.getTestlumReportServer();
        TestlumReportClient.Builder builder = TestlumReportClient.builder()
                .projectName(report.getProjectName())
                .apiKey(server.getApiKey())
                .reportingUrl(server.getServerUrl());
        return withBroker(builder, server.getRabbitConfig());
    }

    private TestlumReportClient.Builder withBroker(final TestlumReportClient.Builder builder,
                                                   final RabbitConfig rabbit) {
        builder.rabbitHost(rabbit.getHost())
                .rabbitUsername(rabbit.getUsername())
                .rabbitPassword(rabbit.getPassword());
        if (StringUtils.isNotBlank(rabbit.getPort())) {
            builder.rabbitPort(Integer.parseInt(rabbit.getPort().trim()));
        }
        if (StringUtils.isNotBlank(rabbit.getVirtualHost())) {
            builder.rabbitVirtualHost(rabbit.getVirtualHost());
        }
        return builder;
    }
}
