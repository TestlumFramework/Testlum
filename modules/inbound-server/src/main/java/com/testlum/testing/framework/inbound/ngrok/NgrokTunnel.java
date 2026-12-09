package com.testlum.testing.framework.inbound.ngrok;

import com.testlum.log.Color;
import com.testlum.log.table.Align;
import com.testlum.log.table.TableBuilder;
import com.testlum.testing.framework.constant.LogMessage;
import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.inbound.server.server.InboundServer;
import com.ngrok.Forwarder;
import com.ngrok.HttpBuilder;
import com.ngrok.Session;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.net.URI;

/**
 * Represents a NgrokTunnel for forwarding requests to a local server.
 */
@Slf4j
public class NgrokTunnel {

    private static final String AUTHTOKEN_ENV = "NGROK_AUTHTOKEN";
    private static final String SESSION_METADATA = "testlum-inbound";
    private static final String ENDPOINT_METADATA = "testlum-webhook-listener";

    private final NgrokConfigProvider config;
    private final InboundServer localServer;
    private volatile Connection connection;

    public NgrokTunnel(final NgrokConfigProvider config, final InboundServer localServer) {
        this.config = config;
        this.localServer = localServer;
    }

    public boolean isRunning() {
        return this.connection != null;
    }

    public synchronized void start() {
        if (!config.isEnabled()) {
            log.debug("Ngrok tunnel is disabled; not starting it");
            return;
        }
        if (this.connection != null) {
            return;
        }
        if (!localServer.isRunning()) {
            throw new DefaultFrameworkException("Local inbound server must be started before ngrok tunnel");
        }
        String target = localServer.getLocalUrl();
        this.connection = connect(target);
        logNgrokStart(target, this.connection.publicUrl());
    }

    public synchronized void stop() {
        Connection current = this.connection;
        if (current == null) {
            return;
        }
        this.connection = null;
        safeClose(current);
    }

    private Connection connect(final String target) {
        String authToken = resolveAuthToken();
        Session session = null;
        try {
            session = Session.withAuthtoken(authToken).metadata(SESSION_METADATA).connect();
            Forwarder.Endpoint endpoint = endpointBuilder(session).forward(URI.create(target).toURL());
            return new Connection(session, endpoint);
        } catch (IOException | RuntimeException e) {
            closeQuietly(session);
            throw new DefaultFrameworkException("Failed to start ngrok tunnel: " + e.getMessage(), e);
        }
    }

    private String resolveAuthToken() {
        String configured = config.authToken();
        String token = hasText(configured) ? configured : System.getenv(AUTHTOKEN_ENV);
        if (!hasText(token)) {
            throw new DefaultFrameworkException(
                    "Ngrok auth token is not configured: provide it in config or via " + AUTHTOKEN_ENV + " env var");
        }
        return token;
    }

    private HttpBuilder endpointBuilder(final Session session) {
        HttpBuilder endpointBuilder = session.httpEndpoint().metadata(ENDPOINT_METADATA);
        String domain = config.reservedDomain();
        return hasText(domain) ? endpointBuilder.domain(domain) : endpointBuilder;
    }

    private static boolean hasText(final String value) {
        return value != null && !value.isBlank();
    }

    private void safeClose(final Connection current) {
        closeQuietly(current.endpoint());
        closeQuietly(current.session());
    }

    private static void closeQuietly(final AutoCloseable closeable) {
        if (closeable == null) {
            return;
        }
        try {
            closeable.close();
        } catch (Exception e) {
            log.warn("Failed to close ngrok tunnel", e);
        }
    }

    private void logNgrokStart(final String target, final String publicUrl) {
        String table = TableBuilder.grid(LogMessage.NGROK_TUNNEL_TABLE_TITLE)
                .columnCount(2)
                .row(LogMessage.NGROK_TUNNEL_TABLE_PUBLIC_URL_ROW, publicUrl)
                .row(LogMessage.NGROK_TUNNEL_TABLE_FORWARD_TO_ROW, target)
                .align(Align.LEFT)
                .color(Color.GREEN)
                .build();
        log.info(table);
    }
}
