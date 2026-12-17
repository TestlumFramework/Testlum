package com.testlum.testing.framework.configuration.inbound;

import com.testlum.testing.framework.EnvToRoutesMap;
import com.testlum.testing.framework.webhook.HttpRouteRegistry;
import com.testlum.testing.framework.webhook.WebhookEndpoint;
import com.testlum.testing.framework.webhook.WebhookMatcherType;
import com.testlum.testing.framework.xml.XMLParsers;
import com.testlum.testing.model.global_config.Routes;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebhookConfigurationTest {

    private static final String NAMESPACE = "http://www.testlum.com/testing/model/global-config";

    @TempDir
    Path dir;

    private final XMLParsers parsers = new XMLParsers();

    @Test
    void httpRoutesOfRoutesXmlAreRegistered() throws IOException {
        Routes routes = parseRoutes("""
                <http>
                    <route alias="STRIPE" path="/hooks/stripe" enabled="true">
                        <matcher><byBodyKey>data.object.id</byBodyKey></matcher>
                    </route>
                    <route alias="GET_PAYMENT" method="GET" path="/bank/v1/payments/{id}" enabled="true">
                        <matcher><byPathVar>id</byPathVar></matcher>
                    </route>
                    <route alias="CREATE_PAYMENT" method="POST" path="/bank/v1/payments" enabled="true"/>
                    <route alias="OLD_HOOK" path="/hooks/old" enabled="false"/>
                </http>
                """);

        HttpRouteRegistry registry = registryOf(Map.of("dev", routes));

        assertEquals(3, registry.getEndpoints().size());
        WebhookEndpoint stripe = registry.find("STRIPE", "dev").orElseThrow();
        assertNull(stripe.getMethod());
        assertEquals(WebhookMatcherType.BODY_KEY, stripe.getMatcherType());
        assertEquals("data.object.id", stripe.getMatcherKey());

        WebhookEndpoint getPayment = registry.find("GET_PAYMENT", "dev").orElseThrow();
        assertEquals("GET", getPayment.getMethod());
        assertEquals(WebhookMatcherType.PATH_VAR, getPayment.getMatcherType());
        assertSame(getPayment, registry.findByRequest("GET", "/bank/v1/payments/42").orElseThrow());
        assertSame(registry.find("CREATE_PAYMENT", "dev").orElseThrow(),
                registry.findByRequest("POST", "/bank/v1/payments").orElseThrow());
        assertTrue(registry.findByRequest("DELETE", "/bank/v1/payments/42").isEmpty());

        assertTrue(registry.find("OLD_HOOK", "dev").isEmpty());
        assertTrue(registry.findByRequest("POST", "/hooks/old").isEmpty());
    }

    @Test
    void routesXmlWithoutGroupsHasNoRoutes() throws IOException {
        HttpRouteRegistry registry = registryOf(Map.of("dev", parseRoutes(""), "stage", new Routes()));

        assertTrue(registry.getEndpoints().isEmpty());
    }

    @Test
    void sameRouteInSeveralEnvironmentsIsOneEndpoint() throws IOException {
        String http = """
                <http>
                    <route alias="STRIPE" method="POST" path="/hooks/stripe" enabled="true"/>
                </http>
                """;
        Map<String, Routes> envs = new LinkedHashMap<>();
        envs.put("dev", parseRoutes(http));
        envs.put("stage", parseRoutes(http));

        HttpRouteRegistry registry = registryOf(envs);

        assertEquals(1, registry.getEndpoints().size());
        assertSame(registry.find("STRIPE", "dev").orElseThrow(), registry.find("STRIPE", "stage").orElseThrow());
    }

    @Test
    void routePathMustStartWithSlash() {
        assertThrows(RuntimeException.class, () -> parseRoutes("""
                <http><route alias="STRIPE" path="hooks/stripe" enabled="true"/></http>
                """));
    }

    @Test
    void routePathCanComeFromVariable() throws IOException {
        Routes routes = parseRoutes("""
                <http><route alias="STRIPE" path="${STRIPE_HOOK_PATH}" enabled="true"/></http>
                """);

        assertEquals("${STRIPE_HOOK_PATH}", routes.getHttp().getRoute().get(0).getPath());
    }

    @Test
    void unknownMethodIsRejected() {
        assertThrows(RuntimeException.class, () -> parseRoutes("""
                <http><route alias="STRIPE" method="FETCH" path="/hooks/stripe" enabled="true"/></http>
                """));
    }

    @Test
    void routeNeedsAlias() {
        assertThrows(RuntimeException.class, () -> parseRoutes("""
                <http><route path="/hooks/stripe" enabled="true"/></http>
                """));
    }

    @Test
    void integrationXmlNoLongerHasWebhooks() throws IOException {
        File integrations = write("integration.xml", """
                <integrations xmlns="%s">
                    <webhooks>
                        <webhook alias="STRIPE" url="https://x.app/hooks/stripe" enabled="true"/>
                    </webhooks>
                </integrations>
                """.formatted(NAMESPACE));

        assertThrows(RuntimeException.class, () -> parsers.forIntegrations().process(integrations));
    }

    private HttpRouteRegistry registryOf(final Map<String, Routes> routesByEnv) {
        return new WebhookConfiguration().httpRouteRegistry(new EnvToRoutesMap(routesByEnv));
    }

    private Routes parseRoutes(final String groups) throws IOException {
        File file = write("routes.xml", """
                <routes xmlns="%s">
                %s
                </routes>
                """.formatted(NAMESPACE, groups));
        return parsers.forRoutes().process(file);
    }

    private File write(final String name, final String content) throws IOException {
        return Files.writeString(dir.resolve(name), content).toFile();
    }
}
