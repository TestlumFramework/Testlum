package com.testlum.testing.framework.interpreter.lib.ui.executor;

import com.testlum.testing.framework.interpreter.lib.ui.ExecutorDependencies;
import com.testlum.testing.framework.report.CommandResult;
import com.testlum.testing.framework.scenario.ScenarioContext;
import com.testlum.testing.framework.util.ResultUtil;
import com.testlum.testing.framework.util.ScreenshotUtil;
import com.testlum.testing.framework.util.UiUtil;
import com.testlum.testing.framework.util.check.ElementChecks;
import com.testlum.testing.model.scenario.Input;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.springframework.context.ApplicationContext;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.File;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InputExecutorTest {

    @Mock
    private UiUtil uiUtil;
    @Mock
    private ScreenshotUtil screenshotUtil;
    @Mock
    private WebDriver driver;
    @Mock
    private ApplicationContext context;

    private final ScenarioContext scenarioContext = new ScenarioContext(Map.of());
    private InputExecutor executor;
    private File scenarioFile;

    @BeforeEach
    void setUp() {
        scenarioFile = mock(File.class);
        when(context.getBean(any(Class.class))).thenAnswer(inv -> mock((Class<?>) inv.getArgument(0)));
        ExecutorDependencies dependencies = ExecutorDependencies.builder()
                .context(context)
                .driver(driver)
                .file(scenarioFile)
                .scenarioContext(scenarioContext)
                .build();
        executor = new InputExecutor(dependencies);
        ReflectionTestUtils.setField(executor, "uiUtil", uiUtil);
        ReflectionTestUtils.setField(executor, "screenshotUtil", screenshotUtil);
    }

    @Nested
    class Execute {

        @Test
        void sendsKeysToElementAndRecordsMetadata() {
            Input input = new Input();
            input.setLocator("username");
            input.setValue("testUser");
            CommandResult result = new CommandResult();
            WebElement element = mock(WebElement.class);
            when(uiUtil.findWebElement(any(), eq("username"), any(), eq(ElementChecks.FOR_WRITING), any()))
                    .thenReturn(element);
            when(uiUtil.resolveSendKeysType(eq("testUser"), eq(element), eq(scenarioFile)))
                    .thenReturn("testUser");

            executor.execute(input, result);

            verify(element).sendKeys("testUser");
            verify(uiUtil).highlightElementIfRequired(anyBoolean(), eq(element), eq(driver));
            verify(screenshotUtil).takeScreenshotAndSaveIfRequired(eq(result), any());
            assertEquals("username", result.getMetadata().get(ResultUtil.INPUT_LOCATOR));
            assertEquals("testUser", result.getMetadata().get(ResultUtil.INPUT_VALUE));
        }

        @Test
        void injectsOrdinaryVariableWithoutEscaping() {
            scenarioContext.set("password", "a\"b\\c/d");
            Input input = new Input();
            input.setLocator("password");
            input.setValue("{{password}}");
            WebElement element = mock(WebElement.class);
            when(uiUtil.findWebElement(any(), eq("password"), any(), eq(ElementChecks.FOR_WRITING), any()))
                    .thenReturn(element);
            when(uiUtil.resolveSendKeysType(any(), eq(element), eq(scenarioFile)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            executor.execute(input, new CommandResult());

            verify(element).sendKeys("a\"b\\c/d");
        }

        @Test
        void resolvesLazyValueOnlyAfterElementIsFound() {
            AtomicBoolean elementFound = new AtomicBoolean();
            scenarioContext.setLazy("code", () -> elementFound.get() ? "123456" : "stale");
            Input input = new Input();
            input.setLocator("otp");
            input.setValue("{{code}}");
            WebElement element = mock(WebElement.class);
            when(uiUtil.findWebElement(any(), eq("otp"), any(), eq(ElementChecks.FOR_WRITING), any()))
                    .thenAnswer(invocation -> {
                        elementFound.set(true);
                        return element;
                    });
            when(uiUtil.resolveSendKeysType(any(), eq(element), eq(scenarioFile)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            executor.execute(input, new CommandResult());

            verify(element).sendKeys("123456");
        }
    }
}
