package com.testlum.testing;

import com.testlum.log.Color;
import com.testlum.testing.framework.*;
import com.testlum.testing.framework.constant.LogMessage;
import com.testlum.testing.framework.context.AliasToStorageOperation;
import com.testlum.testing.framework.env.service.EnvironmentExecutionService;
import com.testlum.testing.framework.exception.IntegrationDisabledException;
import com.testlum.testing.framework.scenario.*;
import com.testlum.testing.framework.util.FileRemover;
import com.testlum.testing.framework.util.LogUtil;
import com.testlum.testing.framework.util.UiLogUtil;
import com.testlum.testing.model.global_config.DelayBetweenScenarioRuns;
import com.testlum.testing.model.global_config.GlobalTestConfiguration;
import com.testlum.testing.report.GlobalScenarioStatCollector;
import com.testlum.testing.report.ReportingService;
import com.testlum.testing.report.ScenarioResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.time.StopWatch;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.converter.ConvertWith;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

@Slf4j
@RequiredArgsConstructor
@SpringBootTest
@ComponentScan(basePackageClasses = RootTest.class, basePackages = {"com.testlum.testing.*"})
@Execution(ExecutionMode.CONCURRENT)
@ContextConfiguration(classes = {RootTest.class})
@TestPropertySource(properties = {"spring.main.banner-mode=off", "spring.test.print-condition-evaluation-report=false"})
@ExtendWith({SpringExtension.class, InvalidScenarioCondition.class})
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class RootTest {

    private final ApplicationContext ctx;

    public Stream<Arguments> prepareTestData() {
        return ctx.getBean(TestSetCollector.class).collect();
    }

    @BeforeAll
    public void beforeAll() throws Exception {
        TestResourceSettings testResourceSettings = ctx.getBean(TestResourceSettings.class);
        ctx.getBean(FileRemover.class).clearActualFiles(testResourceSettings.getScenariosFolder());
        ctx.getBean(ReportingService.class).onRunStart();
    }

    @DisplayName("Execution of test scenarios:")
    @ParameterizedTest(name = "[{index}] path -- {0}")
    @MethodSource("prepareTestData")
    void execution(@ConvertWith(ScenarioArgumentsToNamedConverter.class) final Named<ScenarioArguments> arguments) {
        ScenarioArguments data = arguments.getPayload();
        EnvironmentExecutionService executionService = ctx.getBean(EnvironmentExecutionService.class);
        executionService.runInEnvironment(data.getEnvironment(), () -> prepareAndRun(data));
    }

    private void prepareAndRun(final ScenarioArguments args) {
        boolean ignore = args.getException() instanceof IntegrationDisabledException;
        UiLogUtil uiLogUtil = ctx.getBean(UiLogUtil.class);
        uiLogUtil.logScenarioDetails(args, args.getException(), ignore ? Color.YELLOW : Color.GREEN);
        if (!ignore) {
            setTestScenarioResult(runReportingFailure(args));
        } else {
            String cause = args.getException().getMessage();
            ctx.getBean(ReportingService.class).onScenarioFinished(SkippedScenarioResults.of(args, cause));
        }
    }

    /**
     * A failure that leaves the scenario without a result (e.g. its browser or device could not be started) is
     * reported as a failed scenario and rethrown as is, so the run summary still describes the original failure.
     */
    private ScenarioResult runReportingFailure(final ScenarioArguments args) {
        long startedAt = System.currentTimeMillis();
        StopWatch stopWatch = StopWatch.createStarted();
        try {
            truncateStorages(args);
            ScenarioResult result = new ScenarioRunner(args, ctx).run();
            result.setExecutionTime(stopWatch.getDuration().toMillis());
            return result;
        } catch (Throwable e) {
            ScenarioResult result = SkippedScenarioResults.failed(args, e);
            result.setStartedAt(startedAt);
            result.setExecutionTime(stopWatch.getDuration().toMillis());
            reportResult(result);
            throw e;
        }
    }

    private void truncateStorages(final ScenarioArguments args) {
        if (args.getScenario().getSettings().isTruncateStorages()) {
            SystemDataStoreCleaner systemDataStoreCleaner = ctx.getBean(SystemDataStoreCleaner.class);
            systemDataStoreCleaner.clearAll(ctx.getBean(AliasToStorageOperation.class));
        }
    }

    private void reportResult(final ScenarioResult result) {
        ctx.getBean(GlobalScenarioStatCollector.class).addResult(result);
        ctx.getBean(ReportingService.class).onScenarioFinished(result);
    }

    private void setTestScenarioResult(final ScenarioResult result) {
        reportResult(result);
        if (StringUtils.isNotBlank(result.getCause())) {
            String[] lines = result.getCause().split(System.lineSeparator());
            String message = result.getPath() + " - " + lines[0];
            throw new AssertionError(message, new RuntimeException(result.getCause()));
        }
    }

    @AfterEach
    public void afterEach() throws Exception {
        GlobalTestConfiguration globalTestConfiguration = ctx.getBean(GlobalTestConfiguration.class);
        DelayBetweenScenarioRuns delay = globalTestConfiguration.getDelayBetweenScenarioRuns();
        if (delay != null && delay.isEnabled()) {
            TimeUnit.SECONDS.sleep(delay.getSeconds());
        }
    }

    @AfterAll
    public void afterAll() {
        ConnectionManager connectionManager = ctx.getBean(ConnectionManager.class);
        connectionManager.closeConnections();

        Map<String, String> invalid = ScenarioStatusRegistry.getInvalid();
        Map<String, String> skipped = ScenarioStatusRegistry.getSkipped();

        LogUtil logUtil = ctx.getBean(LogUtil.class);
        logUtil.logInvalidScenariosSummary(invalid, skipped);

        ReportingService reportingService = ctx.getBean(ReportingService.class);
        invalid.forEach((path, reason) ->
                reportingService.onScenarioFinished(SkippedScenarioResults.invalid(path, reason)));
        ScenarioStatusRegistry.getSkippedEntries().forEach(entry ->
                reportingService.onScenarioFinished(SkippedScenarioResults.filteredOut(
                        entry.getKey().file, entry.getKey().scenario, entry.getValue())));
        GlobalScenarioStatCollector globalScenarioStatCollector = ctx.getBean(GlobalScenarioStatCollector.class);
        reportingService.onRunFinished(globalScenarioStatCollector);

        logInvalidScenariosSummary(invalid);
    }

    private void logInvalidScenariosSummary(final Map<String, String> invalid) {
        if (!invalid.isEmpty()) {
            log.error(LogMessage.INVALID_SCENARIOS_SUMMARY, invalid.size());
        }
    }

}