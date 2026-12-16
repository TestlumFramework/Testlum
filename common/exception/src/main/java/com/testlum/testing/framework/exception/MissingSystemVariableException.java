package com.testlum.testing.framework.exception;

import com.testlum.testing.framework.constant.ExceptionMessage;

public final class MissingSystemVariableException extends DefaultFrameworkException implements FormattedFailure {

    public MissingSystemVariableException(final String key) {
        super(ExceptionMessage.ENV_VARIABLE_NOT_FOUND, key);
    }

    @Override
    public String describe() {
        return getMessage();
    }
}