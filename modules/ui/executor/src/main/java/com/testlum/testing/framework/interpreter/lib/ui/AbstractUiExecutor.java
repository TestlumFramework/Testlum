package com.testlum.testing.framework.interpreter.lib.ui;

import com.testlum.testing.framework.FileSearcher;
import com.testlum.testing.framework.report.CommandResult;
import com.testlum.testing.framework.util.*;
import com.testlum.testing.model.scenario.*;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;

import com.testlum.testing.model.scenario.Input;
import com.testlum.testing.model.scenario.SwitchToFrame;
import com.testlum.testing.model.scenario.WebView;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@RequiredArgsConstructor
public abstract class AbstractUiExecutor<T extends AbstractUiCommand> {

    protected final ExecutorDependencies dependencies;
    protected final UiUtil uiUtil;
    protected final ResultUtil resultUtil;
    protected final JavascriptUtil javascriptUtil;
    protected final ImageComparisonUtil imageComparisonUtil;
    protected final ConditionUtil conditionUtil;
    protected final ConfigUtil configUtil;
    protected final FileSearcher fileSearcher;
    protected final LogUtil logUtil;
    protected final UiLogUtil uiLogUtil;
    protected final ScenarioInjectionUtil scenarioInjectionUtil;
    protected final JacksonService jacksonService;
    protected final StringPrettifier stringPrettifier;
    protected final WebDownloadUtil webDownloadUtil;
    protected final ScreenshotUtil screenshotUtil;

    public AbstractUiExecutor(final ExecutorDependencies dependencies) {
        this.dependencies = dependencies;
        this.uiUtil = dependencies.getContext().getBean(UiUtil.class);
        this.resultUtil = dependencies.getContext().getBean(ResultUtil.class);
        this.javascriptUtil = dependencies.getContext().getBean(JavascriptUtil.class);
        this.imageComparisonUtil = dependencies.getContext().getBean(ImageComparisonUtil.class);
        this.conditionUtil = dependencies.getContext().getBean(ConditionUtil.class);
        this.configUtil = dependencies.getContext().getBean(ConfigUtil.class);
        this.fileSearcher = dependencies.getContext().getBean(FileSearcher.class);
        this.logUtil = dependencies.getContext().getBean(LogUtil.class);
        this.uiLogUtil = dependencies.getContext().getBean(UiLogUtil.class);
        this.scenarioInjectionUtil = dependencies.getContext().getBean(ScenarioInjectionUtil.class);
        this.jacksonService = dependencies.getContext().getBean(JacksonService.class);
        this.stringPrettifier = dependencies.getContext().getBean(StringPrettifier.class);
        this.webDownloadUtil = dependencies.getContext().getBean(WebDownloadUtil.class);
        this.screenshotUtil = dependencies.getContext().getBean(ScreenshotUtil.class);
    }

    public final void apply(final T o, final CommandResult result) {
        T t = injectCommand(o);
        result.setComment(t.getComment());
        uiLogUtil.logUICommand(result.getId(), t);
        if (conditionUtil.isTrue(t.getCondition(), dependencies.getScenarioContext(), result)) {
            execute(t, result);
        }
    }

    private T injectCommand(final T o) {
        if (Objects.isNull(o) || o instanceof WebRepeat || o instanceof NativeRepeat
            || o instanceof MobilebrowserRepeat) {
            return o;
        }
        @SuppressWarnings("unchecked")
        T copiedObject = jacksonService.deepCopy(o, (Class<T>) o.getClass());
        if (copiedObject instanceof WebVar webVar) {
            processExpression(webVar.getExpression());
        }
        if (copiedObject instanceof NativeVar nativeVar) {
            processExpression(nativeVar.getExpression());
        }
        return injectCopiedCommand(copiedObject);
    }

    private T injectCopiedCommand(final T copiedObject) {
        if (copiedObject instanceof SwitchToFrame || copiedObject instanceof WebView) {
            return injectWithoutNestedCommands(copiedObject);
        }
        if (copiedObject instanceof Input input) {
            return injectWithoutInputValue(copiedObject, input);
        }
        return injectCopy(copiedObject);
    }

    private T injectCopy(final T copy) {
        return scenarioInjectionUtil.injectObject(copy, dependencies.getScenarioContext());
    }

    /**
     * Nested commands are injected when they run: a variable defined inside the frame or web view
     * does not exist yet at this point, and one defined earlier may change before it is used.
     */
    private T injectWithoutNestedCommands(final T container) {
        List<AbstractUiCommand> nestedCommands = new ArrayList<>(getNestedCommands(container));
        getNestedCommands(container).clear();
        T injected = injectCopy(container);
        getNestedCommands(injected).addAll(nestedCommands);
        return injected;
    }

    private List<AbstractUiCommand> getNestedCommands(final T container) {
        return container instanceof SwitchToFrame frame
                ? frame.getClickOrInputOrAssert() : ((WebView) container).getClickOrInputOrAssert();
    }

    /**
     * Waiting for the element may outlive time-dependent vars (e.g., TOTP code),
     * so the value is left as is here and InputExecutor injects it right before typing.
     */
    private T injectWithoutInputValue(final T command, final Input input) {
        String value = input.getValue();
        input.setValue(null);
        T injected = injectCopy(command);
        ((Input) injected).setValue(value);
        return injected;
    }

    private void processExpression(final FromExpression fromExpression) {
        if (Objects.isNull(fromExpression)) {
            return;
        }
        fromExpression.setValue(dependencies.getScenarioContext().injectSpel(fromExpression.getValue()));
    }

    protected abstract void execute(T o, CommandResult result);

    protected String inject(final String original) {
        return dependencies.getScenarioContext().inject(original);
    }

    protected String getContentIfFile(final String fileOrContent) {
        if (StringUtils.isNotBlank(fileOrContent)) {
            String content = fileSearcher.searchFileToString(fileOrContent, dependencies.getFile());
            return inject(content);
        }
        return fileOrContent;
    }
}
