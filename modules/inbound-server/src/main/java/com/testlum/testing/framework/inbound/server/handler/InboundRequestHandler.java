package com.testlum.testing.framework.inbound.server.handler;

import com.testlum.testing.framework.inbound.server.dto.InboundRequest;
import com.testlum.testing.framework.inbound.server.dto.InboundResponse;

/**
 * A single point of connection between @{link InboundServer} and rest of the system.
 */
@FunctionalInterface
public interface InboundRequestHandler {

    /**
     * Handles the inbound request and returns the response.
     */
    InboundResponse handle(InboundRequest request);

}
