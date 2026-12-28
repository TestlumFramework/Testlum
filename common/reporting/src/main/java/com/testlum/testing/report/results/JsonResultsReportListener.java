package com.testlum.testing.report.results;

import com.testlum.testing.report.GlobalScenarioStatCollector;
import com.testlum.testing.report.ReportListener;
import com.testlum.testing.report.ScenarioResult;
import com.testlum.testing.report.server.ScenarioReportMapper;
import lombok.RequiredArgsConstructor;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Saves every scenario execution, skipped and invalid ones included, as soon as it finishes, so the results
 * collected so far survive a run that is stopped or killed.
 */
@RequiredArgsConstructor
public class JsonResultsReportListener implements ReportListener {

    private final RunResultsStore store;
    private final ScenarioReportMapper scenarioReportMapper;
    private final AtomicInteger passed = new AtomicInteger();
    private final AtomicInteger failed = new AtomicInteger();
    private final AtomicInteger skipped = new AtomicInteger();

    @Override
    public void onScenarioFinished(final ScenarioResult result) {
        counterOf(result).incrementAndGet();
        store.saveScenario(scenarioReportMapper.map(result));
    }

    @Override
    public void onRunFinished(final GlobalScenarioStatCollector collector) {
        store.saveRunFinished(new RunCounts(passed.get(), failed.get(), skipped.get()));
    }

    private AtomicInteger counterOf(final ScenarioResult result) {
        if (result.isSkipped()) {
            return skipped;
        }
        return result.isSuccess() ? passed : failed;
    }
}
