package com.testlum.testing.framework.inbound.ngrok;

import com.ngrok.Forwarder;
import com.ngrok.Session;

record Connection(Session session, Forwarder.Endpoint endpoint) {

    String publicUrl() {
        return endpoint.getUrl();
    }

}
