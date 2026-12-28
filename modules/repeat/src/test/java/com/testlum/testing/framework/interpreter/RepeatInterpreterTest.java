package com.testlum.testing.framework.interpreter;

import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.interpreter.lib.InterpreterDependencies;
import com.testlum.testing.framework.interpreter.lib.RepeatCommandRunner;
import com.testlum.testing.framework.repeat.RepeatIteration;
import com.testlum.testing.framework.report.CommandResult;
import com.testlum.testing.framework.variations.GlobalVariations;
import com.testlum.testing.model.global_config.GlobalTestConfiguration;
import com.testlum.testing.model.scenario.AbstractCommand;
import com.testlum.testing.model.scenario.Repeat;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.invocation.InvocationOnMock;
import org.springframework.context.ApplicationContext;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RepeatInterpreterTest {

    private RepeatCommandRunner repeatCommandRunner;
    private GlobalVariations globalVariations;
    private RepeatInterpreter interpreter;

    @BeforeEach
    void setUp() {
        repeatCommandRunner = mock(RepeatCommandRunner.class);
        globalVariations = mock(GlobalVariations.class);
        ApplicationContext context = mock(ApplicationContext.class);
        when(context.getBean(any(Class.class))).thenAnswer(inv -> mock((Class<?>) inv.getArgument(0)));
        when(context.getBean(GlobalTestConfiguration.class)).thenReturn(new GlobalTestConfiguration());
        when(context.getBean(RepeatCommandRunner.class)).thenReturn(repeatCommandRunner);
        when(context.getBean(GlobalVariations.class)).thenReturn(globalVariations);
        InterpreterDependencies dependencies = mock(InterpreterDependencies.class);
        when(dependencies.getContext()).thenReturn(context);
        interpreter = new RepeatInterpreter(dependencies);
    }

    private void runnerRecordsOneStepPerCommand() {
        doAnswer(this::recordSteps).when(repeatCommandRunner).runCommands(any(), any(), any(), any());
    }

    private Object recordSteps(final InvocationOnMock invocation) {
        List<AbstractCommand> commands = invocation.getArgument(0);
        List<CommandResult> stepResults = invocation.getArgument(3);
        for (AbstractCommand command : commands) {
            CommandResult stepResult = new CommandResult();
            stepResults.add(stepResult);
            if (command instanceof Repeat) {
                interpreter.acceptImpl((Repeat) command, stepResult);
            }
        }
        return null;
    }

    private static Repeat timesRepeat(final int times, final AbstractCommand... commands) {
        Repeat repeat = new Repeat();
        repeat.setTimes(times);
        repeat.getCommands().addAll(List.of(commands));
        return repeat;
    }

    private static List<Object> values(final List<CommandResult> stepResults, final String key) {
        return stepResults.stream().map(step -> step.getMetadata().get(key)).collect(Collectors.toList());
    }

    @Nested
    class TimesRepeat {

        @Test
        void labelsStepsWithIterationAndTotal() {
            runnerRecordsOneStepPerCommand();
            CommandResult result = new CommandResult();

            interpreter.acceptImpl(timesRepeat(3, mock(AbstractCommand.class), mock(AbstractCommand.class)), result);

            List<CommandResult> steps = result.getSubCommandsResult();
            assertEquals(List.of(1, 1, 2, 2, 3, 3), values(steps, RepeatIteration.CURRENT_ITERATION));
            assertEquals(List.of(3, 3, 3, 3, 3, 3), values(steps, RepeatIteration.TOTAL_ITERATIONS));
            assertFalse(steps.stream()
                    .anyMatch(step -> step.getMetadata().containsKey(RepeatIteration.REPEAT_VARIATION)));
        }

        @Test
        void labelsStepRecordedBeforeScenarioIsStopped() {
            DefaultFrameworkException stop = new DefaultFrameworkException("stop scenario");
            doAnswer(invocation -> {
                recordSteps(invocation);
                List<CommandResult> stepResults = invocation.getArgument(3);
                if (stepResults.size() == 2) {
                    throw stop;
                }
                return null;
            }).when(repeatCommandRunner).runCommands(any(), any(), any(), any());
            CommandResult result = new CommandResult();

            assertThrows(DefaultFrameworkException.class,
                    () -> interpreter.acceptImpl(timesRepeat(3, mock(AbstractCommand.class)), result));

            List<CommandResult> steps = result.getSubCommandsResult();
            assertEquals(List.of(1, 2), values(steps, RepeatIteration.CURRENT_ITERATION));
            assertEquals(List.of(3, 3), values(steps, RepeatIteration.TOTAL_ITERATIONS));
        }

        @Test
        void nestedRepeatGetsOuterLabelAndItsStepsGetInnerLabel() {
            runnerRecordsOneStepPerCommand();
            Repeat inner = timesRepeat(3, mock(AbstractCommand.class));
            CommandResult result = new CommandResult();

            interpreter.acceptImpl(timesRepeat(2, inner), result);

            List<CommandResult> outerSteps = result.getSubCommandsResult();
            assertEquals(List.of(1, 2), values(outerSteps, RepeatIteration.CURRENT_ITERATION));
            assertEquals(List.of(2, 2), values(outerSteps, RepeatIteration.TOTAL_ITERATIONS));
            for (CommandResult nestedRepeatResult : outerSteps) {
                List<CommandResult> innerSteps = nestedRepeatResult.getSubCommandsResult();
                assertEquals(List.of(1, 2, 3), values(innerSteps, RepeatIteration.CURRENT_ITERATION));
                assertEquals(List.of(3, 3, 3), values(innerSteps, RepeatIteration.TOTAL_ITERATIONS));
            }
        }
    }

    @Nested
    class VariationsRepeat {

        @Test
        void labelsStepsWithIterationTotalAndVariationRow() {
            runnerRecordsOneStepPerCommand();
            when(globalVariations.getVariations("users.csv"))
                    .thenReturn(List.of(row("anna", "admin"), row("bob", "guest")));
            Repeat repeat = new Repeat();
            repeat.setVariations("users.csv");
            repeat.getCommands().add(mock(AbstractCommand.class));
            CommandResult result = new CommandResult();

            interpreter.acceptImpl(repeat, result);

            List<CommandResult> steps = result.getSubCommandsResult();
            assertEquals(List.of(1, 2), values(steps, RepeatIteration.CURRENT_ITERATION));
            assertEquals(List.of(2, 2), values(steps, RepeatIteration.TOTAL_ITERATIONS));
            assertEquals(List.of("login=anna, role=admin", "login=bob, role=guest"),
                    values(steps, RepeatIteration.REPEAT_VARIATION));
        }

        private Map<String, String> row(final String login, final String role) {
            Map<String, String> row = new LinkedHashMap<>();
            row.put("login", login);
            row.put("role", role);
            return row;
        }
    }
}
