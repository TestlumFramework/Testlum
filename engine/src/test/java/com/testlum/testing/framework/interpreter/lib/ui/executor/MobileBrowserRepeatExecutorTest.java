package com.testlum.testing.framework.interpreter.lib.ui.executor;

import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.interpreter.lib.SubCommandRunner;
import com.testlum.testing.framework.interpreter.lib.ui.ExecutorDependencies;
import com.testlum.testing.framework.repeat.RepeatIteration;
import com.testlum.testing.framework.report.CommandResult;
import com.testlum.testing.framework.util.ResultUtil;
import com.testlum.testing.framework.util.UiUtil;
import com.testlum.testing.framework.variations.GlobalVariations;
import com.testlum.testing.model.scenario.AbstractUiCommand;
import com.testlum.testing.model.scenario.Click;
import com.testlum.testing.model.scenario.MobilebrowserRepeat;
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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MobileBrowserRepeatExecutorTest {

    @Mock
    private ResultUtil resultUtil;
    @Mock
    private UiUtil uiUtil;
    @Mock
    private SubCommandRunner subCommandRunner;
    @Mock
    private GlobalVariations globalVariations;
    @Mock
    private ApplicationContext context;
    @Mock
    private WebDriver driver;

    private MobileBrowserRepeatExecutor executor;

    @BeforeEach
    void setUp() {
        when(context.getBean(any(Class.class))).thenAnswer(inv -> mock((Class<?>) inv.getArgument(0)));
        when(context.getBean(SubCommandRunner.class)).thenReturn(subCommandRunner);
        when(context.getBean(GlobalVariations.class)).thenReturn(globalVariations);
        ExecutorDependencies deps = ExecutorDependencies.builder()
                .context(context)
                .driver(driver)
                .build();
        executor = new MobileBrowserRepeatExecutor(deps);
        ReflectionTestUtils.setField(executor, "resultUtil", resultUtil);
    }

    @Nested
    class Execute {
        @Test
        void simpleRepeatWithZeroTimes() {
            MobilebrowserRepeat repeat = new MobilebrowserRepeat();
            repeat.setTimes(0);
            CommandResult result = new CommandResult();
            assertDoesNotThrow(() -> executor.execute(repeat, result));
            assertNotNull(result.getSubCommandsResult());
        }

        @Test
        void simpleRepeatWithPositiveTimes() {
            MobilebrowserRepeat repeat = new MobilebrowserRepeat();
            repeat.setTimes(2);
            repeat.getClickOrInputOrAssert().addAll(new ArrayList<>());
            CommandResult result = new CommandResult();
            assertDoesNotThrow(() -> executor.execute(repeat, result));
        }
    }

    @Nested
    class IterationLabels {

        @Test
        void timesRepeatLabelsEveryStepWithIterationAndTotal() {
            MobilebrowserRepeat repeat = new MobilebrowserRepeat();
            repeat.setTimes(3);
            repeat.getClickOrInputOrAssert().addAll(List.of(new Click(), new Click()));
            CommandResult result = new CommandResult();
            doAnswer(invocation -> recordSteps(invocation))
                    .when(subCommandRunner).runCommands(any(), any(), any(), any());

            executor.execute(repeat, result);

            List<CommandResult> steps = result.getSubCommandsResult();
            assertEquals(List.of(1, 1, 2, 2, 3, 3), values(steps, RepeatIteration.CURRENT_ITERATION));
            assertEquals(List.of(3, 3, 3, 3, 3, 3), values(steps, RepeatIteration.TOTAL_ITERATIONS));
            assertFalse(steps.stream()
                    .anyMatch(step -> step.getMetadata().containsKey(RepeatIteration.REPEAT_VARIATION)));
        }

        @Test
        void variationsRepeatLabelsEveryStepWithVariationRow() {
            MobilebrowserRepeat repeat = new MobilebrowserRepeat();
            repeat.setVariations("users.csv");
            repeat.getClickOrInputOrAssert().add(new Click());
            CommandResult result = new CommandResult();
            when(globalVariations.getVariations("users.csv"))
                    .thenReturn(List.of(row("anna", "admin"), row("bob", "guest")));
            doAnswer(invocation -> recordSteps(invocation))
                    .when(subCommandRunner).runCommands(any(), any(), any(), any());

            executor.execute(repeat, result);

            List<CommandResult> steps = result.getSubCommandsResult();
            assertEquals(List.of(1, 2), values(steps, RepeatIteration.CURRENT_ITERATION));
            assertEquals(List.of(2, 2), values(steps, RepeatIteration.TOTAL_ITERATIONS));
            assertEquals(List.of("login=anna, role=admin", "login=bob, role=guest"),
                    values(steps, RepeatIteration.REPEAT_VARIATION));
        }

        @Test
        void stepRecordedBeforeScenarioIsStoppedIsStillLabelled() {
            MobilebrowserRepeat repeat = new MobilebrowserRepeat();
            repeat.setTimes(3);
            repeat.getClickOrInputOrAssert().add(new Click());
            CommandResult result = new CommandResult();
            doAnswer(invocation -> recordStepsAndStopOnSecondStep(invocation))
                    .when(subCommandRunner).runCommands(any(), any(), any(), any());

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
