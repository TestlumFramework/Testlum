package com.testlum.starter.failure;

import com.testlum.log.LogFormat;
import com.testlum.testing.framework.constant.LogMessage;
import com.testlum.testing.framework.exception.FormattedFailure;
import com.testlum.testing.framework.xml.XSDException;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.function.Consumer;

@Slf4j
public final class StartupFailureReporter {

    private static final String ADDITIONAL_INFO = "Full stacktrace:";
    private static final String STACKTRACE_HINT = "Run with --stacktrace to see the full stack trace";

    private static final Set<Throwable> REPORTED =
            Collections.synchronizedSet(Collections.newSetFromMap(new IdentityHashMap<>()));

    private static volatile boolean stacktraceRequested;

    private StartupFailureReporter() {
    }

    public static void showStacktraces(final boolean requested) {
        stacktraceRequested = requested;
    }

    public static void report(final String headline, final Throwable failure) {
        report(headline, failure, StacktraceMode.ON_REQUEST);
    }

    public static void report(final String headline, final Throwable failure, final StacktraceMode mode) {
        if (failure == null) {
            return;
        }
        REPORTED.add(CauseChain.of(failure).root());
        log.error(LogFormat.withRed(constructReport(headline, failure, mode)));
    }

    public static boolean wasReported(final Throwable failure) {
        return failure != null && REPORTED.contains(CauseChain.of(failure).root());
    }

    static String constructReport(final String headline, final Throwable failure, final StacktraceMode mode) {
        FormattedFailure formatted = FormattedFailure.findIn(failure);
        CauseChain chain = CauseChain.of(failure);
        String newLine = System.lineSeparator();
        return newLine + LogMessage.LINE + newLine
                + headline + newLine
                + describe(formatted, chain) + newLine
                + detailsOf(formatted, failure, chain, mode)
                + LogMessage.LINE;
    }

    private static String detailsOf(final FormattedFailure formatted,
                                    final Throwable failure,
                                    final CauseChain chain,
                                    final StacktraceMode mode) {
        if (chain.root() instanceof XSDException) {
            return StringUtils.EMPTY;
        }
        if (mode.prints(stacktraceRequested)) {
            return stacktraceOf(failure);
        }
        return formatted == null ? hint() : StringUtils.EMPTY;
    }

    private static String stacktraceOf(final Throwable failure) {
        String newLine = System.lineSeparator();
        return newLine + ADDITIONAL_INFO + newLine + toString(failure::printStackTrace);
    }

    private static String hint() {
        String newLine = System.lineSeparator();
        return newLine + STACKTRACE_HINT + newLine;
    }

    private static String describe(final FormattedFailure formatted, final CauseChain chain) {
        if (formatted != null) {
            return formatted.describe();
        }
        if (chain.root() instanceof XSDException schemaFailure) {
            return schemaFailure.getFile() + System.lineSeparator() + schemaFailure.getMessage();
        }
        return String.join(System.lineSeparator(), chain.lines());
    }

    private static String toString(final Consumer<PrintWriter> writer) {
        StringWriter stringWriter = new StringWriter();
        PrintWriter printWriter = new PrintWriter(stringWriter);
        writer.accept(printWriter);
        return stringWriter.toString();
    }

}
