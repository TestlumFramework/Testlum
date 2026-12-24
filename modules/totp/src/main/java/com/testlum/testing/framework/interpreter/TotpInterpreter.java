package com.testlum.testing.framework.interpreter;

import com.testlum.testing.framework.interpreter.lib.AbstractInterpreter;
import com.testlum.testing.framework.interpreter.lib.InterpreterDependencies;
import com.testlum.testing.framework.interpreter.lib.InterpreterForClass;
import com.testlum.testing.framework.report.CommandResult;
import com.testlum.testing.framework.totp.util.TotpUtil;
import com.testlum.testing.model.scenario.Totp;

@InterpreterForClass(Totp.class)
public class TotpInterpreter extends AbstractInterpreter<Totp> {

    private final TotpUtil totpUtil;

    public TotpInterpreter(final InterpreterDependencies dependencies) {
        super(dependencies);
        this.totpUtil = dependencies.getContext().getBean(TotpUtil.class);
    }

    @Override
    protected void acceptImpl(final Totp o, final CommandResult result) {
        Totp totp = injectCommand(o);
        totpUtil.addInfo(totp.getName(), totp.getAlias(), totp.getSecret(), result);
        dependencies.getScenarioContext().setLazy(totp.getName(),
                totpUtil.createSupplier(totp.getAlias(), totp.getSecret(), dependencies.getEnvironment()));
    }
}
