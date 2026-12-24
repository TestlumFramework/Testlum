package com.testlum.testing.framework.interpreter;

import com.testlum.testing.framework.configuration.ConfigProvider;
import com.testlum.testing.framework.interpreter.lib.InterpreterDependencies;
import com.testlum.testing.framework.interpreter.lib.InterpreterScanner;
import com.testlum.testing.framework.interpreter.lib.ui.AbstractUiExecutor;
import com.testlum.testing.framework.interpreter.lib.ui.ExecutorDependencies;
import com.testlum.testing.framework.interpreter.lib.ui.ExecutorScanner;
import com.testlum.testing.framework.interpreter.lib.ui.executor.TotpExecutor;
import com.testlum.testing.framework.report.CommandResult;
import com.testlum.testing.framework.scenario.ScenarioContext;
import com.testlum.testing.framework.totp.util.TotpUtil;
import com.testlum.testing.framework.util.ConditionProvider;
import com.testlum.testing.framework.util.ConditionUtil;
import com.testlum.testing.framework.util.InjectionService;
import com.testlum.testing.framework.util.IntegrationsProvider;
import com.testlum.testing.framework.util.JacksonService;
import com.testlum.testing.framework.util.ScenarioInjectionUtil;
import com.testlum.testing.framework.util.SystemVariableService;
import com.testlum.testing.framework.variations.GlobalVariationsProvider;
import com.testlum.testing.framework.wait.util.WaitUtil;
import com.testlum.testing.model.global_config.GlobalTestConfiguration;
import com.testlum.testing.model.scenario.AbstractUiCommand;
import com.testlum.testing.model.scenario.Input;
import com.testlum.testing.model.scenario.SwitchToFrame;
import com.testlum.testing.model.scenario.Totp;
import com.testlum.testing.model.scenario.UiTotp;
import com.testlum.testing.model.scenario.WebView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TotpLazyInjectionTest {

    private static final String SECRET = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";

    private final ScenarioContext scenarioContext = new ScenarioContext(Map.of("secret", SECRET, "frame", "otp-frame"));
    private final ApplicationContext context = mock(ApplicationContext.class);
    private ExecutorDependencies uiDependencies;

    @BeforeEach
    void setUp() {
        JacksonService jackson = new JacksonService();
        when(context.getBean(any(Class.class))).thenAnswer(inv -> mock((Class<?>) inv.getArgument(0)));
        when(context.getBean(JacksonService.class)).thenReturn(jackson);
        when(context.getBean(ScenarioInjectionUtil.class)).thenReturn(new ScenarioInjectionUtil(
                mock(GlobalVariationsProvider.class), new InjectionService(jackson, new SystemVariableService())));
        when(context.getBean(TotpUtil.class)).thenReturn(
                new TotpUtil(mock(IntegrationsProvider.class), mock(WaitUtil.class)));
        ConditionUtil conditionUtil = mock(ConditionUtil.class);
        when(conditionUtil.isTrue(any(), any(), any())).thenReturn(true);
        when(context.getBean(ConditionUtil.class)).thenReturn(conditionUtil);
        ConditionProvider conditionProvider = mock(ConditionProvider.class);
        when(conditionProvider.isTrue(any(), any(), any())).thenReturn(true);
        when(context.getBean(ConditionProvider.class)).thenReturn(conditionProvider);
        when(context.getBean(ConfigProvider.class)).thenReturn(mock(ConfigProvider.class));
        when(context.getBean(GlobalTestConfiguration.class)).thenReturn(mock(GlobalTestConfiguration.class));
        uiDependencies = ExecutorDependencies.builder().context(context).scenarioContext(scenarioContext)
                .environment("dev").build();
    }

    @Test
    void interpreterRegistersInjectableCode() {
        Totp totp = new Totp();
        totp.setName("code");
        totp.setSecret("{{secret}}");

        new TotpInterpreter(InterpreterDependencies.builder().context(context).scenarioContext(scenarioContext)
                .position(new AtomicInteger()).environment("dev").build()).apply(totp, new CommandResult());

        assertTrue(scenarioContext.inject("{{code}}").matches("\\d{6}"));
    }

    @Test
    void uiExecutorRegistersInjectableCode() {
        UiTotp totp = new UiTotp();
        totp.setName("code");
        totp.setSecret("{{secret}}");

        new TotpExecutor(uiDependencies).apply(totp, new CommandResult());

        assertTrue(scenarioContext.inject("{{code}}").matches("\\d{6}"));
    }

    @Test
    void frameCommandsAreNotInjectedBeforeTheyRun() {
        SwitchToFrame frame = new SwitchToFrame();
        frame.setLocator("{{frame}}");
        frame.getClickOrInputOrAssert().addAll(List.of(new UiTotp(), input("{{definedInsideFrame}}")));

        SwitchToFrame executed = applyAndCapture(frame);

        assertEquals("otp-frame", executed.getLocator());
        assertEquals(2, executed.getClickOrInputOrAssert().size());
        assertEquals("{{definedInsideFrame}}", ((Input) executed.getClickOrInputOrAssert().get(1)).getValue());
        assertEquals(2, frame.getClickOrInputOrAssert().size());
    }

    @Test
    void webViewCommandsAreNotInjectedBeforeTheyRun() {
        WebView webView = new WebView();
        webView.getClickOrInputOrAssert().add(input("{{definedInsideWebView}}"));

        WebView executed = applyAndCapture(webView);

        assertEquals("{{definedInsideWebView}}", ((Input) executed.getClickOrInputOrAssert().get(0)).getValue());
    }

    @Test
    void inputValueIsLeftForTheInputExecutor() {
        scenarioContext.setLazy("code", () -> fail("must not be calculated"));
        Input input = input("{{code}}");
        input.setLocator("{{frame}}");

        Input executed = applyAndCapture(input);

        assertEquals("{{code}}", executed.getValue());
        assertEquals("otp-frame", executed.getLocator());
        assertEquals("{{code}}", input.getValue());
    }

    @Test
    void scannersDiscoverTotpCommands() {
        assertEquals(TotpInterpreter.class, new InterpreterScanner().getInterpreters().get(Totp.class));
        assertEquals(TotpExecutor.class, new ExecutorScanner().getExecutors().get(UiTotp.class));
    }

    private Input input(final String value) {
        Input input = new Input();
        input.setValue(value);
        return input;
    }

    private <T extends AbstractUiCommand> T applyAndCapture(final T command) {
        CapturingExecutor<T> executor = new CapturingExecutor<>(uiDependencies);
        executor.apply(command, new CommandResult());
        return executor.executed;
    }

    private static final class CapturingExecutor<T extends AbstractUiCommand> extends AbstractUiExecutor<T> {
        private T executed;

        private CapturingExecutor(final ExecutorDependencies dependencies) {
            super(dependencies);
        }

        @Override
        protected void execute(final T command, final CommandResult result) {
            executed = command;
        }
    }
}
