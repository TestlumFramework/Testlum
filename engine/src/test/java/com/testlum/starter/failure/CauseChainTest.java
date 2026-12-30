package com.testlum.starter.failure;

import com.testlum.testing.framework.exception.DefaultFrameworkException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.BeanCreationException;

import java.net.ConnectException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class CauseChainTest {

    private static final String OWN_MESSAGE = "Report server is enabled, but its broker is unreachable";

    @Test
    void startsAtTheOutermostTestlumExceptionAndDropsTheWrappersAroundIt() {
        Throwable refused = new ConnectException("Connection refused");
        Throwable own = new DefaultFrameworkException(OWN_MESSAGE, refused);
        Throwable failure = new BeanCreationException("Error creating bean with name 'reportingService'", own);
        assertEquals(List.of(OWN_MESSAGE, "Caused by: Connection refused"), CauseChain.of(failure).lines());
    }

    @Test
    void fallsBackToTheRootCauseWhenNoTestlumExceptionIsInvolved() {
        Throwable root = new IllegalStateException("port is busy");
        Throwable failure = new BeanCreationException("Error creating bean", new RuntimeException("wrapper", root));
        assertEquals(List.of("port is busy"), CauseChain.of(failure).lines());
    }

    @Test
    void namesTheExceptionWhenItHasNoMessage() {
        Throwable failure = new BeanCreationException("Error creating bean", new NullPointerException());
        assertEquals(List.of("NullPointerException"), CauseChain.of(failure).lines());
    }

    @Test
    void skipsALinkWhoseTextIsAlreadyShown() {
        Throwable refused = new ConnectException("Connection refused");
        Throwable broker = new DefaultFrameworkException("Could not connect to broker at localhost:5674", refused);
        Throwable failure = new DefaultFrameworkException(OWN_MESSAGE + ": " + broker.getMessage(), broker);
        assertEquals(List.of(failure.getMessage(), "Caused by: Connection refused"),
                CauseChain.of(failure).lines());
    }

    @Test
    void findsTheRootCause() {
        Throwable root = new ConnectException("Connection refused");
        Throwable failure = new BeanCreationException("Error creating bean",
                new DefaultFrameworkException(OWN_MESSAGE, root));
        assertSame(root, CauseChain.of(failure).root());
    }

    @Test
    void survivesAFailureThatCausesItself() {
        Throwable first = new IllegalStateException("first");
        Throwable second = new IllegalStateException("second", first);
        first.initCause(second);
        assertEquals(List.of("second"), CauseChain.of(first).lines());
    }
}
