package com.testlum.starter.failure;

/**
 * Decides whether a reported failure carries its full stack trace.
 */
public enum StacktraceMode {

    ON_REQUEST {
        @Override
        boolean prints(final boolean requested) {
            return requested;
        }
    },

    ALWAYS {
        @Override
        boolean prints(final boolean requested) {
            return true;
        }
    };

    abstract boolean prints(boolean requested);
}
