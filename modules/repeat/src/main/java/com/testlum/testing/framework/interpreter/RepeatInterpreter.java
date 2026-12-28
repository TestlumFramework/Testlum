package com.testlum.testing.framework.interpreter;

import com.testlum.log.LogFormat;
import com.testlum.testing.framework.constant.ExceptionMessage;
import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.interpreter.lib.AbstractInterpreter;
import com.testlum.testing.framework.interpreter.lib.InterpreterDependencies;
import com.testlum.testing.framework.interpreter.lib.InterpreterForClass;
import com.testlum.testing.framework.interpreter.lib.RepeatCommandRunner;
import com.testlum.testing.framework.repeat.RepeatIteration;
import com.testlum.testing.framework.report.CommandResult;
import com.testlum.testing.framework.variations.GlobalVariations;
import com.testlum.testing.model.scenario.AbstractCommand;
import com.testlum.testing.model.scenario.Repeat;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static java.lang.String.format;

@Slf4j
@InterpreterForClass(Repeat.class)
public class RepeatInterpreter extends AbstractInterpreter<Repeat> {

    private static final String COMMAND_REPEAT_FINISHED_LOG =
            LogFormat.withYellow("------- Repeat is finished -------");
    private static final String COMMAND_REPEAT_WITH_INDEX_RUN_LOG =
            LogFormat.withCyan("------- Repeat Run %d/%d -------");
    private static final String COMMAND_REPEAT_WITH_VARIATION_RUN_LOG =
            LogFormat.withCyan("------- Repeat Variation %d/%d: %s -------");

    private final RepeatCommandRunner repeatCommandsRunner;
    private final GlobalVariations globalVariations;

    public RepeatInterpreter(final InterpreterDependencies dependencies) {
        super(dependencies);
        repeatCommandsRunner = dependencies.getContext().getBean(RepeatCommandRunner.class);
        globalVariations = dependencies.getContext().getBean(GlobalVariations.class);
    }

    @Override
    protected void acceptImpl(final Repeat repeat, final CommandResult result) {
        List<CommandResult> subCommandsResult = new LinkedList<>();
        result.setSubCommandsResult(subCommandsResult);
        validateRepeatType(repeat);
        if (StringUtils.isNotBlank(repeat.getVariations())) {
            runRepeatWithVariations(repeat, result, subCommandsResult);
        } else {
            runSimpleRepeat(repeat, result, subCommandsResult);
        }
        log.info(COMMAND_REPEAT_FINISHED_LOG);
    }

    private void runRepeatWithVariations(final Repeat repeat,
                                         final CommandResult result,
                                         final List<CommandResult> subCommandsResult) {
        log.info(LogFormat.table("Variations", repeat.getVariations()));
        result.put("Variations", repeat.getVariations());
        List<AbstractCommand> commands = repeat.getCommands();
        List<Map<String, String>> variations = globalVariations.getVariations(repeat.getVariations());
        for (int i = 0; i < variations.size(); i++) {
            Map<String, String> variationMap = variations.get(i);
            log.info(format(COMMAND_REPEAT_WITH_VARIATION_RUN_LOG, i + 1, variations.size(), variationMap.toString()));
            List<AbstractCommand> injectedForThisRound = commands.stream()
                    .map(command -> injectObjectVariation(command, variationMap))
                    .collect(Collectors.toList());

            RepeatIteration.ofVariation(i + 1, variations.size(), variationMap).run(subCommandsResult,
                    () -> runCommands(injectedForThisRound, result, subCommandsResult));
        }
    }

    private void runSimpleRepeat(final Repeat repeat,
                                 final CommandResult result,
                                 final List<CommandResult> subCommandsResult) {
        log.info(LogFormat.table("Times", repeat.getTimes()));
        result.put("Times", repeat.getTimes());
        for (int i = 0; i < repeat.getTimes(); i++) {
            log.info(format(COMMAND_REPEAT_WITH_INDEX_RUN_LOG, i + 1, repeat.getTimes()));
            RepeatIteration.ofTimes(i + 1, repeat.getTimes()).run(subCommandsResult,
                    () -> runCommands(repeat.getCommands(), result, subCommandsResult));
        }
    }

    private void runCommands(final List<AbstractCommand> commands,
                             final CommandResult result,
                             final List<CommandResult> subCommandsResult) {
        this.repeatCommandsRunner.runCommands(commands, dependencies, result, subCommandsResult);
    }

    @SuppressWarnings("unchecked")
    private <T> T injectObjectVariation(final T t, final Map<String, String> variation) {
        String asJson = jacksonService.writeValueToCopiedString(t);
        String injected = globalVariations.getValue(asJson, variation, dependencies.getScenarioContext());
        return jacksonService.readCopiedValue(injected, (Class<T>) t.getClass());
    }

    private void validateRepeatType(final Repeat repeat) {
        Integer times = repeat.getTimes();
        String variations = repeat.getVariations();
        if (times == null && StringUtils.isBlank(variations)) {
            throw new DefaultFrameworkException(ExceptionMessage.REPEAT_TYPE_IS_NOT_PROVIDED);
        }
    }
}
