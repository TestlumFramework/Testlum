package com.testlum.testing;

import com.testlum.testing.framework.SystemDataStoreCleaner;
import com.testlum.testing.framework.env.service.EnvironmentExecutionService;
import com.testlum.testing.framework.exception.DriverCreationException;
import com.testlum.testing.framework.scenario.ScenarioArguments;
import com.testlum.testing.framework.util.MobileUtil;
import com.testlum.testing.framework.configuration.ui.NativeDriverFactory;
import com.testlum.testing.model.global_config.Environment;
import com.testlum.testing.model.global_config.NativeDevice;
import com.testlum.testing.model.scenario.Overview;
import com.testlum.testing.model.scenario.Scenario;
import com.testlum.testing.model.scenario.Settings;
import com.testlum.testing.report.GlobalScenarioStatCollector;
import com.testlum.testing.report.ReportListener;
import com.testlum.testing.report.ReportingService;
import com.testlum.testing.report.ScenarioResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class RootTestStartFailureTest {

    private final Map<Class<?>, Object> beans = new HashMap<>();
    private final GlobalScenarioStatCollector collector = new GlobalScenarioStatCollector();
    private final ReportListener listener = mock(ReportListener.class);
    private final Settings settings = new Settings();
    private EnvironmentExecutionService executionService;
    private RootTest rootTest;

    @BeforeEach
    void setUp() {
        final Environment environment = new Environment();
        environment.setFolder("dev");
        environment.setThreads(1);
        executionService = new EnvironmentExecutionService(List.of(environment));
        beans.put(EnvironmentExecutionService.class, executionService);
        beans.put(GlobalScenarioStatCollector.class, collector);
        beans.put(ReportingService.class, new ReportingService(List.of(listener)));
        final ApplicationContext ctx = mock(ApplicationContext.class);
        when(ctx.getBean(any(Class.class))).thenAnswer(
                call -> beans.computeIfAbsent(call.getArgument(0), type -> mock(type)));
        rootTest = new RootTest(ctx);
    }

    @AfterEach
    void tearDown() {
        executionService.shutdown();
    }

    @Test
    void deviceThatDoesNotStartIsReportedOnceAsFailedScenario() {
        final DriverCreationException failure = new DriverCreationException("Appium is down", false, null);
        final MobileUtil mobileUtil = mock(MobileUtil.class);
        final NativeDriverFactory driverFactory = mock(NativeDriverFactory.class);
        when(mobileUtil.getNativeDeviceBy(any(), any())).thenReturn(Optional.of(new NativeDevice()));
        when(driverFactory.createDriver(any())).thenThrow(failure);
        beans.put(MobileUtil.class, mobileUtil);
        beans.put(NativeDriverFactory.class, driverFactory);

        assertFailureIsReported(failure, "Appium is down");
    }

    @Test
    void storageThatCannotBeTruncatedIsReportedAsFailedScenario() {
        final IllegalStateException failure = new IllegalStateException("db is down");
        final SystemDataStoreCleaner cleaner = mock(SystemDataStoreCleaner.class);
        doThrow(failure).when(cleaner).clearAll(any());
        beans.put(SystemDataStoreCleaner.class, cleaner);
        settings.setTruncateStorages(true);

        assertFailureIsReported(failure, "db is down");
    }

    private void assertFailureIsReported(final Throwable failure, final String cause) {
        final Throwable thrown = assertThrows(RuntimeException.class,
                () -> rootTest.execution(Named.of("login", arguments())));

        assertSame(failure, thrown.getCause());
        assertEquals(1, collector.getResults().size());
        final ScenarioResult result = collector.getResults().get(0);
        assertFalse(result.isSuccess());
        assertFalse(result.isSkipped());
        assertEquals(cause, result.getCause());
        assertEquals("pixel", result.getNativeDevice());
        verify(listener, times(1)).onScenarioFinished(result);
    }

    private ScenarioArguments arguments() {
        final Overview overview = new Overview();
        overview.setName("Login");
        final Scenario scenario = new Scenario();
        scenario.setOverview(overview);
        scenario.setSettings(settings);
        final ScenarioArguments arguments = ScenarioArguments.builder()
                .file(new File("login.xml")).scenario(scenario).nativeDevice("pixel")
                .variations(new HashMap<>()).build();
        arguments.setEnvironment("dev");
        return arguments;
    }
}
