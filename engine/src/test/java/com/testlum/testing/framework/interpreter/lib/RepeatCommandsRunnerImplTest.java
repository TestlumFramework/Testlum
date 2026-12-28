package com.testlum.testing.framework.interpreter.lib;

import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.repeat.RepeatIteration;
import com.testlum.testing.framework.report.CommandResult;
import com.testlum.testing.framework.util.ConfigUtil;
import com.testlum.testing.framework.util.LogUtil;
import com.testlum.testing.framework.util.ResultUtil;
import com.testlum.testing.model.scenario.AbstractCommand;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.context.ApplicationContext;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RepeatCommandsRunnerImplTest {

    @Mock
    private ResultUtil resultUtil;
    @Mock
    private ConfigUtil configUtil;
    @Mock
    private LogUtil logUtil;
    @Mock
    private InterpreterProvider interpreterProvider;

    private RepeatCommandsRunnerImpl runner;

    @BeforeEach
    void setUp() {
        runner = new RepeatCommandsRunnerImpl(resultUtil, configUtil, logUtil, interpreterProvider);
    }

    @Nested
    class RunCommands {

        @Test
        void emptyCommandListDoesNothing() {
            final List<AbstractCommand> commands = new ArrayList<>();
            final CommandResult result = new CommandResult();
            final InterpreterDependencies dependencies = mock(InterpreterDependencies.class);
            final List<CommandResult> subResults = new ArrayList<>();

            runner.runCommands(commands, dependencies, result, subResults);

            verify(resultUtil).setExecutionResultIfSubCommandsFailed(result);
            verify(interpreterProvider, never()).getAppropriateInterpreter(any(), any());
            assertTrue(subResults.isEmpty());
        }

        @Test
        void iteratesOverCommands() {
            final AbstractCommand cmd1 = mock(AbstractCommand.class);
            final AbstractCommand cmd2 = mock(AbstractCommand.class);
            final List<AbstractCommand> commands = List.of(cmd1, cmd2);
            final CommandResult result = new CommandResult();
            final CommandResult stepResult = new CommandResult();
            final InterpreterDependencies dependencies = mock(InterpreterDependencies.class);
            final AtomicInteger position = new AtomicInteger(0);
            when(dependencies.getPosition()).thenReturn(position);
            when(resultUtil.newCommandResultInstance(any(AtomicInteger.class), any(AbstractCommand.class)))
                    .thenReturn(stepResult);

            @SuppressWarnings("unchecked")
            final AbstractInterpreter<AbstractCommand> interpreter = mock(AbstractInterpreter.class);
            when(interpreterProvider.getAppropriateInterpreter(any(), eq(dependencies)))
                    .thenReturn(interpreter);

            final ApplicationContext ctx = mock(ApplicationContext.class);
            final AutowireCapableBeanFactory beanFactory = mock(AutowireCapableBeanFactory.class);
            when(ctx.getAutowireCapableBeanFactory()).thenReturn(beanFactory);
            when(dependencies.getContext()).thenReturn(ctx);

            final List<CommandResult> subResults = new ArrayList<>();
            runner.runCommands(commands, dependencies, result, subResults);

            verify(resultUtil, times(2))
                    .newCommandResultInstance(any(AtomicInteger.class), any(AbstractCommand.class));
            verify(resultUtil).setExecutionResultIfSubCommandsFailed(result);
            assertEquals(2, subResults.size());
        }

        @Test
        void exceptionDuringExecutionIsHandled() {
            final AbstractCommand cmd = mock(AbstractCommand.class);
            final List<AbstractCommand> commands = List.of(cmd);
            final CommandResult result = new CommandResult();
            final CommandResult stepResult = new CommandResult();
            final InterpreterDependencies dependencies = mock(InterpreterDependencies.class);
            final AtomicInteger position = new AtomicInteger(0);
            when(dependencies.getPosition()).thenReturn(position);
            when(resultUtil.newCommandResultInstance(any(AtomicInteger.class), any(AbstractCommand.class)))
                    .thenReturn(stepResult);

            @SuppressWarnings("unchecked")
            final AbstractInterpreter<AbstractCommand> interpreter = mock(AbstractInterpreter.class);
            RuntimeException ex = new RuntimeException("interpreter failed");
            doThrow(ex).when(interpreter).apply(any(), any());
            when(interpreterProvider.getAppropriateInterpreter(any(), eq(dependencies)))
                    .thenReturn(interpreter);

            final ApplicationContext ctx = mock(ApplicationContext.class);
            final AutowireCapableBeanFactory beanFactory = mock(AutowireCapableBeanFactory.class);
            when(ctx.getAutowireCapableBeanFactory()).thenReturn(beanFactory);
            when(dependencies.getContext()).thenReturn(ctx);

            final List<CommandResult> subResults = new ArrayList<>();
            runner.runCommands(commands, dependencies, result, subResults);

            verify(resultUtil).setExceptionResult(stepResult, ex);
            verify(logUtil).logException(ex);
            verify(configUtil).checkIfStopScenarioOnFailure(ex);
        }

        @Test
        void executionTimeIsLogged() {
            final AbstractCommand cmd = mock(AbstractCommand.class);
            final List<AbstractCommand> commands = List.of(cmd);
            final CommandResult result = new CommandResult();
            final CommandResult stepResult = new CommandResult();
            final InterpreterDependencies dependencies = mock(InterpreterDependencies.class);
            final AtomicInteger position = new AtomicInteger(0);
            when(dependencies.getPosition()).thenReturn(position);
            when(resultUtil.newCommandResultInstance(any(AtomicInteger.class), any(AbstractCommand.class)))
                    .thenReturn(stepResult);

            @SuppressWarnings("unchecked")
            final AbstractInterpreter<AbstractCommand> interpreter = mock(AbstractInterpreter.class);
            when(interpreterProvider.getAppropriateInterpreter(any(), eq(dependencies)))
                    .thenReturn(interpreter);

            final ApplicationContext ctx = mock(ApplicationContext.class);
            final AutowireCapableBeanFactory beanFactory = mock(AutowireCapableBeanFactory.class);
            when(ctx.getAutowireCapableBeanFactory()).thenReturn(beanFactory);
            when(dependencies.getContext()).thenReturn(ctx);

            final List<CommandResult> subResults = new ArrayList<>();
            runner.runCommands(commands, dependencies, result, subResults);

            verify(logUtil).logExecutionTime(anyLong(), eq(cmd));
        }

        @Test
        void sharedPositionIsPassedForEachCommand() {
            final AbstractCommand cmd1 = mock(AbstractCommand.class);
            final AbstractCommand cmd2 = mock(AbstractCommand.class);
            final List<AbstractCommand> commands = List.of(cmd1, cmd2);
            final CommandResult result = new CommandResult();
            final CommandResult stepResult = new CommandResult();
            final InterpreterDependencies dependencies = mock(InterpreterDependencies.class);
            final AtomicInteger position = new AtomicInteger(0);
            when(dependencies.getPosition()).thenReturn(position);
            when(resultUtil.newCommandResultInstance(any(AtomicInteger.class), any(AbstractCommand.class)))
                    .thenReturn(stepResult);

            @SuppressWarnings("unchecked")
            final AbstractInterpreter<AbstractCommand> interpreter = mock(AbstractInterpreter.class);
            when(interpreterProvider.getAppropriateInterpreter(any(), eq(dependencies)))
                    .thenReturn(interpreter);

            final ApplicationContext ctx = mock(ApplicationContext.class);
            final AutowireCapableBeanFactory beanFactory = mock(AutowireCapableBeanFactory.class);
            when(ctx.getAutowireCapableBeanFactory()).thenReturn(beanFactory);
            when(dependencies.getContext()).thenReturn(ctx);

            final List<CommandResult> subResults = new ArrayList<>();
            runner.runCommands(commands, dependencies, result, subResults);

            verify(resultUtil).newCommandResultInstance(same(position), eq(cmd1));
            verify(resultUtil).newCommandResultInstance(same(position), eq(cmd2));
        }
    }

    @Nested
    class IterationLabels {

        private final AbstractCommand command = mock(AbstractCommand.class);
        private final InterpreterDependencies dependencies = mock(InterpreterDependencies.class);
        private final List<CommandResult> stepResults = new LinkedList<>();
        private final CommandResult result = new CommandResult();
        @SuppressWarnings("unchecked")
        private final AbstractInterpreter<AbstractCommand> interpreter = mock(AbstractInterpreter.class);

        @BeforeEach
        void setUpRunnerCollaborators() {
            ApplicationContext ctx = mock(ApplicationContext.class);
            when(ctx.getAutowireCapableBeanFactory()).thenReturn(mock(AutowireCapableBeanFactory.class));
            when(dependencies.getContext()).thenReturn(ctx);
            when(dependencies.getPosition()).thenReturn(new AtomicInteger(0));
            when(resultUtil.newCommandResultInstance(any(AtomicInteger.class), any(AbstractCommand.class)))
                    .thenAnswer(invocation -> new CommandResult());
            when(interpreterProvider.getAppropriateInterpreter(any(), eq(dependencies))).thenReturn(interpreter);
        }

        @Test
        void everyStepOfEveryIterationIsLabelled() {
            for (int i = 1; i <= 3; i++) {
                RepeatIteration.ofTimes(i, 3).run(stepResults,
                        () -> runner.runCommands(List.of(command, command), dependencies, result, stepResults));
            }

            assertEquals(List.of(1, 1, 2, 2, 3, 3), iterations());
        }

        @Test
        void stepThatStopsTheScenarioIsStillLabelled() {
            RuntimeException failure = new RuntimeException("step failed");
            doThrow(failure).when(interpreter).apply(any(), any());
            doThrow(new DefaultFrameworkException(failure)).when(configUtil).checkIfStopScenarioOnFailure(failure);

            assertThrows(DefaultFrameworkException.class, () -> RepeatIteration.ofTimes(2, 3).run(stepResults,
                    () -> runner.runCommands(List.of(command, command), dependencies, result, stepResults)));

            assertEquals(List.of(2), iterations());
            assertEquals(3, stepResults.get(0).getMetadata().get(RepeatIteration.TOTAL_ITERATIONS));
        }

        private List<Object> iterations() {
            return stepResults.stream()
                    .map(step -> step.getMetadata().get(RepeatIteration.CURRENT_ITERATION))
                    .collect(Collectors.toList());
        }
    }
}
