package com.testlum.testing.framework.schema;

import com.testlum.testing.framework.interpreter.lib.InterpreterScanner;
import com.testlum.testing.framework.interpreter.lib.ui.ExecutorScanner;
import jakarta.xml.bind.annotation.XmlType;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Commands that the engine can run. A command without a handler of its own is run by its parent, but only when
 * the parent runs all its nested commands itself: hotKey does, web passes each of them to a separate executor.
 */
final class CommandHandlers {

    private final ScenarioSchema schema;
    private final Set<String> handledTypes;

    CommandHandlers(final ScenarioSchema schema) {
        this.schema = schema;
        this.handledTypes = Stream.concat(
                        new InterpreterScanner().getInterpreters().keySet().stream(),
                        new ExecutorScanner().getExecutors().keySet().stream())
                .map(command -> command.getAnnotation(XmlType.class))
                .filter(Objects::nonNull)
                .map(XmlType::name)
                .collect(Collectors.toSet());
    }

    boolean hasOwnHandler(final SchemaType type) {
        return handledTypes.contains(type.name());
    }

    boolean canRun(final SchemaType command) {
        return hasOwnHandler(command) || isRunByParents(command);
    }

    private boolean isRunByParents(final SchemaType command) {
        List<SchemaType> parents = schema.parentsOf(command);
        return !parents.isEmpty() && parents.stream().allMatch(this::runsNestedCommands);
    }

    private boolean runsNestedCommands(final SchemaType parent) {
        return hasOwnHandler(parent) && parent.nestedTypes().stream().noneMatch(this::hasOwnHandler);
    }
}
