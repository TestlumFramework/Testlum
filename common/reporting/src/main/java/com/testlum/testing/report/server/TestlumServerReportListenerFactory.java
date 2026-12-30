package com.testlum.testing.report.server;

import com.testlum.testing.model.global_config.GlobalTestConfiguration;
import com.testlum.testing.report.ReportListener;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Creates the listener streaming a run to the Testlum report server, or nothing when the server cannot
 * be reported to — the run then goes on without that report.
 */
@Lazy
@Component
@RequiredArgsConstructor
public class TestlumServerReportListenerFactory {

    private final GlobalTestConfiguration globalTestConfiguration;
    private final TestlumReportClientFactory clientFactory;
    private final ScenarioReportMapper scenarioReportMapper;
    private final ProjectConfigSnapshotMapper projectConfigSnapshotMapper;

    public Optional<ReportListener> create() {
        return clientFactory.create(globalTestConfiguration.getReport())
                .map(client -> new TestlumServerReportListener(globalTestConfiguration, client,
                        scenarioReportMapper, projectConfigSnapshotMapper));
    }
}
