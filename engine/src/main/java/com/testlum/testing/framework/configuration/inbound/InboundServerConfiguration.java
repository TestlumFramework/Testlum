package com.testlum.testing.framework.configuration.inbound;

import com.testlum.testing.framework.inbound.InboundServerLifecycle;
import com.testlum.testing.framework.inbound.ngrok.NgrokTunnel;
import com.testlum.testing.framework.inbound.server.handler.InboundRequestHandler;
import com.testlum.testing.framework.inbound.server.server.InboundServer;
import com.testlum.testing.framework.inbound.server.server.impl.JdkInboundServer;
import com.testlum.testing.framework.webhook.WebhookBuffer;
import com.testlum.testing.framework.webhook.WebhookIntegrationRegistry;
import com.testlum.testing.framework.webhook.WebhookRequestHandler;
import com.testlum.testing.model.global_config.GlobalTestConfiguration;
import com.testlum.testing.model.global_config.HttpServer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class InboundServerConfiguration {

    public static final int DEFAULT_INBOUND_SERVER_PORT = 58743;
    public static final int MAX_PENDING_CONNECTIONS = 50;

    @Bean
    public InboundRequestHandler inboundRequestHandler(final WebhookIntegrationRegistry webhookIntegrationRegistry,
                                                       final WebhookBuffer webhookBuffer) {
        return new WebhookRequestHandler(webhookIntegrationRegistry, webhookBuffer);
    }

    @Bean
    public InboundServer inboundServer(final InboundRequestHandler handler,
                                       final GlobalTestConfiguration globalTestConfiguration) {
        HttpServer httpServer = globalTestConfiguration.getHttpServer();
        if (httpServer == null) {
            return defaultInboundServer(handler);
        }
        return new JdkInboundServer(
                httpServer.isEnabled(), httpServer.getHost(), httpServer.getPort(),
                httpServer.getMaxThreads(), handler);
    }

    @Bean(initMethod = "start", destroyMethod = "stop")
    public InboundServerLifecycle inboundServerLifecycle(final InboundServer inboundServer,
                                                         @Autowired(required = false) final NgrokTunnel ngrokTunnel,
                                                         final GlobalTestConfiguration globalTestConfiguration) {
        HttpServer httpServer = globalTestConfiguration.getHttpServer();
        boolean enabled = httpServer != null && httpServer.isEnabled();
        return new InboundServerLifecycle(enabled, inboundServer, ngrokTunnel);
    }

    private JdkInboundServer defaultInboundServer(final InboundRequestHandler handler) {
        return new JdkInboundServer(
                false, "127.0.0.1", DEFAULT_INBOUND_SERVER_PORT, MAX_PENDING_CONNECTIONS, handler);
    }

}
