package com.testlum.testing.framework.configuration.inbound;

import com.testlum.testing.framework.inbound.ngrok.NgrokConfigProvider;
import com.testlum.testing.framework.inbound.ngrok.NgrokTunnel;
import com.testlum.testing.framework.inbound.server.server.InboundServer;
import com.testlum.testing.model.global_config.GlobalTestConfiguration;
import com.testlum.testing.model.global_config.HttpServer;
import com.testlum.testing.model.global_config.Ngrok;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class NgrokConfiguration {

    @Bean
    public NgrokConfigProvider ngrokConfigProvider(final GlobalTestConfiguration globalTestConfiguration) {
        HttpServer httpServer = globalTestConfiguration.getHttpServer();
        if (httpServer == null || httpServer.getNgrok() == null || !httpServer.isEnabled()) {
            return disabledNgrokConfigProvider();
        }
        Ngrok ngrokConfig = httpServer.getNgrok();
        return new NgrokConfigProviderImpl(ngrokConfig);
    }

    @Bean(destroyMethod = "stop")
    public NgrokTunnel ngrokTunnel(final NgrokConfigProvider config,
                                   final InboundServer localServer) {
        if (!config.isEnabled()) {
            return null;
        }
        return new NgrokTunnel(config, localServer);
    }

    private NgrokConfigProvider disabledNgrokConfigProvider() {
        return new DisabledNgrokConfigProvider();
    }

    private class NgrokConfigProviderImpl implements NgrokConfigProvider {
       private final Ngrok ngrokConfig;


        private NgrokConfigProviderImpl(final Ngrok ngrokConfig) {
            this.ngrokConfig = ngrokConfig;
        }

        @Override
        public boolean isEnabled() {
            return ngrokConfig.isEnabled();
        }

        @Override
        public String authToken() {
            return ngrokConfig.getAuthToken();
        }

        @Override
        public String reservedDomain() {
            return ngrokConfig.getReservedDomain();
        }
    }

    private class DisabledNgrokConfigProvider implements NgrokConfigProvider {
        @Override
        public boolean isEnabled() {
            return false;
        }

        @Override
        public String authToken() {
            return "";
        }

        @Override
        public String reservedDomain() {
            return "";
        }
    }

}
