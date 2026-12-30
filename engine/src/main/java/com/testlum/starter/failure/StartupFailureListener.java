package com.testlum.starter.failure;

import org.springframework.boot.context.event.ApplicationFailedEvent;
import org.springframework.context.ApplicationListener;

public class StartupFailureListener implements ApplicationListener<ApplicationFailedEvent> {

    @Override
    public void onApplicationEvent(final ApplicationFailedEvent event) {
        StartupFailureReporter.report(FailureHeadline.CONTEXT_NOT_INITIALIZED, event.getException());
    }

}
