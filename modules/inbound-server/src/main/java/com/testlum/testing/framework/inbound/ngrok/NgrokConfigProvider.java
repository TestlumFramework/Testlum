package com.testlum.testing.framework.inbound.ngrok;

/**
 * Provider of ngrok configuration.
 */
public interface NgrokConfigProvider {

    boolean isEnabled();

    String authToken();

    String reservedDomain();

}
