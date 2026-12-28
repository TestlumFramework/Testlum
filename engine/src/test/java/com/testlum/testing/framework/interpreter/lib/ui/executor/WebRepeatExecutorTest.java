package com.testlum.testing.framework.interpreter.lib.ui.executor;

import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.interpreter.lib.SubCommandRunner;
import com.testlum.testing.framework.interpreter.lib.ui.ExecutorDependencies;
import com.testlum.testing.framework.repeat.RepeatIteration;
import com.testlum.testing.framework.report.CommandResult;
import com.testlum.testing.framework.scenario.ScenarioContext;
import com.testlum.testing.framework.util.ScenarioInjectionUtil;
import com.testlum.testing.framework.variations.GlobalVariations;
import com.testlum.testing.model.scenario.AbstractUiCommand;
import com.testlum.testing.model.scenario.Click;
import com.testlum.testing.model.scenario.WebRepeat;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.invocation.InvocationOnMock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.openqa.selenium.WebDriver;
import org.springframework.context.ApplicationContext;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WebRepeatExecutorTest {

    @Mock
    private SubCommandRunner repeatCommandsRunner;
    @Mock
    private GlobalVariations globalVariations;
    @Mock
    private ScenarioInjectionUtil scenarioInjectionUtil;
    @Mock
    private ScenarioContext scenarioContext;
    @Mock
    private WebDriver driver;
    @Mock
    private ApplicationContext context;

    private WebRepeatExecutor executor;

    @BeforeEach
    void setUp() {
        when(context.getBean(any(Class.class))).thenAnswer(inv -> mock((Class<?>) inv.getArgument(0)));
        ExecutorDependencies dependencies = ExecutorDependencies.builder()
                .context(context)
                .driver(driver)
                .scenarioContext(scenarioContext)
                .build();
        executor = new WebRepeatExecutor(dependencies);
        ReflectionTestUtils.setField(executor, "repeatCommandsRunner", repeatCommandsRunner);
        ReflectionTestUtils.setField(executor, "globalVariations", globalVariations);
        ReflectionTestUtils.setField(executor, "scenarioInjectionUtil", scenarioInjectionUtil);
    }

    @Nested
    class SimpleRepeat {

        @Test
        void repeatsCommandsGivenNumberOfTimes() {
            WebRepeat repeat = new WebRepeat();
            repeat.setTimes(3);
            Click click = new Click();
            click.setLocator("btn");
            click.setComment("click button");
            repeat.getClickOrInputOrAssert().add(click);
            CommandResult result = new CommandResult();

            executor.execute(repeat, result);

            verify(repeatCommandsRunner, times(3)).runCommands(any(), any(), any(), any());
            assertNotNull(result.getSubCommandsResult());
        }
    }

    @Nested
    class VariationsRepeat {

        @Test
        void usesVariationsToInjectCommands() {
            WebRepeat repeat = new WebRepeat();
            repeat.setVariations("data.csv");
            Click click = new Click();
            click.setLocator("btn");
            click.setComment("click button");
            repeat.getClickOrInputOrAssert().add(click);
            CommandResult result = new CommandResult();
            Map<String, String> variation = Map.of("key", "value");
            when(globalVariations.getVariations("data.csv")).thenReturn(List.of(variation));
            when(scenarioInjectionUtil.injectObjectVariation(any(), any(), any())).thenReturn(click);

            executor.execute(repeat, result);

            verify(repeatCommandsRunner).runCommands(any(), any(), any(), any());
            assertNotNull(result.getSubCommandsResult());
        }
    }

    @Nested
    class IterationLabels {

        @Test
        void timesRepeatLabelsEveryStepWithIterationAndTotal() {
            WebRepeat repeat = new WebRepeat();
            repeat.setTimes(3);
            repeat.getClickOrInputOrAssert().addAll(List.of(new Click(), new Click()));
            CommandResult result = new CommandResult();
            doAnswer(invocation -> recordSteps(invocation))
                    .when(repeatCommandsRunner).runCommands(any(), any(), any(), any());

            executor.execute(repeat, result);

            List<CommandResult> steps = result.getSubCommandsResult();
            assertEquals(List.of(1, 1, 2, 2, 3, 3), values(steps, RepeatIteration.CURRENT_ITERATION));
            assertEquals(List.of(3, 3, 3, 3, 3, 3), values(steps, RepeatIteration.TOTAL_ITERATIONS));
            assertFalse(steps.stream()
                    .anyMatch(step -> step.getMetadata().containsKey(RepeatIteration.REPEAT_VARIATION)));
        }

        @Test
        void variationsRepeatLabelsEveryStepWithVariationRow() {
            WebRepeat repeat = new WebRepeat();
            repeat.setVariations("users.csv");
            repeat.getClickOrInputOrAssert().add(new Click());
            when(globalVariations.getVariations("users.csv"))
                    .thenReturn(List.of(row("anna", "admin"), row("bob", "guest")));
            when(scenarioInjectionUtil.injectObjectVariation(any(), any(), any())).thenReturn(new Click());
            doAnswer(invocation -> recordSteps(invocation))
                    .when(repeatCommandsRunner).runCommands(any(), any(), any(), any());
            CommandResult result = new CommandResult();

            executor.execute(repeat, result);

            List<CommandResult> steps = result.getSubCommandsResult();
            assertEquals(List.of(1, 2), values(steps, RepeatIteration.CURRENT_ITERATION));
            assertEquals(List.of(2, 2), values(steps, RepeatIteration.TOTAL_ITERATIONS));
            assertEquals(List.of("login=anna, role=admin", "login=bob, role=guest"),
                    values(steps, RepeatIteration.REPEAT_VARIATION));
        }

        @Test
        void stepRecordedBeforeScenarioIsStoppedIsStillLabelled() {
            WebRepeat repeat = new WebRepeat();
            repeat.setTimes(3);
            repeat.getClickOrInputOrAssert().add(new Click());
            CommandResult result = new CommandResult();
            doAnswer(invocation -> recordStepsAndStopOnSecondStep(invocation))
                    .when(repeatCommandsRunner).runCommands(any(), any(), any(), any());

            assertThrows(DefaultFrameworkException.class, () -> executor.execute(repeat, result));

            List<CommandResult> steps = result.getSubCommandsResult();
            assertEquals(List.of(1, 2), values(steps, RepeatIteration.CURRENT_ITERATION));
            assertEquals(List.of(3, 3), values(steps, RepeatIteration.TOTAL_ITERATIONS));
        }
    }

    private static Object recordSteps(final InvocationOnMock invocation) {
        List<AbstractUiCommand> commands = invocation.getArgument(0);
        List<CommandResult> stepResults = invocation.getArgument(3);
        commands.forEach(command -> stepResults.add(new CommandResult()));
        return null;
    }

    private static Object recordStepsAndStopOnSecondStep(final InvocationOnMock invocation) {
        recordSteps(invocation);
        List<CommandResult> stepResults = invocation.getArgument(3);
        if (stepResults.size() == 2) {
            throw new DefaultFrameworkException("stop scenario");
        }
        return null;
    }

    private static List<Object> values(final List<CommandResult> stepResults, final String key) {
        return stepResults.stream().map(step -> step.getMetadata().get(key)).collect(Collectors.toList());
    }

    private static Map<String, String> row(final String login, final String role) {
        Map<String, String> row = new LinkedHashMap<>();
        row.put("login", login);
        row.put("role", role);
        return row;
    }
}
