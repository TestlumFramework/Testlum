package com.testlum.testing.framework.inbound.ngrok;

import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.inbound.server.server.InboundServer;
import com.ngrok.Forwarder;
import com.ngrok.HttpBuilder;
import com.ngrok.Session;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.net.URL;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Represents a NgrokTunnel for forwarding requests to a local server.
 */
@Slf4j
public class NgrokTunnel {

    private final NgrokConfigProvider config;
    private final InboundServer localServer;
    private final AtomicBoolean isRunning = new AtomicBoolean(false);
    private volatile Session session;
    private volatile Forwarder forwarder;
    @Getter
    private volatile String publicUrl;

    public NgrokTunnel(final NgrokConfigProvider config, final InboundServer localServer) {
        this.config = config;
        this.localServer = localServer;
    }

    public boolean isRunning() {
        return isRunning.get();
    }

    public synchronized void start() {
        if (isRunning.get()) {
            return;
        }
        if (!localServer.isRunning()) {
            throw new DefaultFrameworkException("Local inbound server must be started before ngrok tunnel");
        }
        try {
            connect();
        } catch (Exception e) {
            safeClose();
            throw startFailure(e);
        }
    }

    private void connect() throws IOException {
        this.session = openSession();
        String target = localTarget();
        Forwarder.Endpoint endpoint = listenerBuilder().forward(new URL(target));
        this.forwarder = endpoint;
        this.publicUrl = endpoint.getUrl();
        isRunning.set(true);
        logNgrokStart(target);
    }

    private Session openSession() throws IOException {
        Session.Builder sessionBuilder = (config.authToken() == null || config.authToken().isBlank())
                ? Session.withAuthtokenFromEnv()
                : Session.withAuthtoken(config.authToken());
        return sessionBuilder.metadata("testlum-inbound").connect();
    }

    private HttpBuilder listenerBuilder() {
        HttpBuilder listenerBuilder = session.httpEndpoint().metadata("testlum-webhook-listener");
        if (config.reservedDomain() != null && !config.reservedDomain().isBlank()) {
            listenerBuilder = listenerBuilder.domain(config.reservedDomain());
        }
        return listenerBuilder;
    }

    private String localTarget() {
        String localHost = "0.0.0.0".equals(localServer.getHost()) ? "127.0.0.1" : localServer.getHost();
        return "http://" + localHost + ":" + localServer.getPort();
    }

    private static DefaultFrameworkException startFailure(final Exception e) {
        boolean authTokenProblem = e.getMessage() != null && e.getMessage().toLowerCase().contains("authtoken");
        return new DefaultFrameworkException("Failed to start ngrok tunnel: " + e.getMessage()
                + (authTokenProblem ? " (check ngrok auth token in config or NGROK_AUTHTOKEN env var)" : ""), e);
    }

    private void logNgrokStart(final String target) {
        log.info("============================================================");
        log.info(" ngrok tunnel STARTED ");
        log.info("    public URL: " + publicUrl);
        log.info("    forward to: " + target);
        log.info("============================================================");
    }

    public synchronized void stop() {
        if (!isRunning.compareAndSet(true, false)) {
            return;
        }
        safeClose();
    }

    private void safeClose() {
        closeQuietly(forwarder);
        closeQuietly(session);
        forwarder = null;
        session = null;
        publicUrl = null;
    }

    private static void closeQuietly(final AutoCloseable c) {
        if (c == null) {
            return;
        }
        try {
            c.close();
        } catch (Exception ignored) {
            // ignored exception
        }
    }
}
