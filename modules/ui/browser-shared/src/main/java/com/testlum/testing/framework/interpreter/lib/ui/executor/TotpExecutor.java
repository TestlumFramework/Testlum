package com.testlum.testing.framework.interpreter.lib.ui.executor;

import com.testlum.testing.framework.interpreter.lib.ui.AbstractUiExecutor;
import com.testlum.testing.framework.interpreter.lib.ui.ExecutorDependencies;
import com.testlum.testing.framework.interpreter.lib.ui.ExecutorForClass;
import com.testlum.testing.framework.report.CommandResult;
import com.testlum.testing.framework.totp.util.TotpUtil;
import com.testlum.testing.model.scenario.UiTotp;

@ExecutorForClass(UiTotp.class)
public class TotpExecutor extends AbstractUiExecutor<UiTotp> {

    private final TotpUtil totpUtil;

    public TotpExecutor(final ExecutorDependencies dependencies) {
        super(dependencies);
        this.totpUtil = dependencies.getContext().getBean(TotpUtil.class);
    }

    @Override
    protected void execute(final UiTotp totp, final CommandResult result) {
        totpUtil.addInfo(totp.getName(), totp.getAlias(), totp.getSecret(), result);
        dependencies.getScenarioContext().setLazy(totp.getName(),
                totpUtil.createSupplier(totp.getAlias(), totp.getSecret(), dependencies.getEnvironment()));
    }
}
