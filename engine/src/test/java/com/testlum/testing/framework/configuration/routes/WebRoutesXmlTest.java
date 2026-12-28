package com.testlum.testing.framework.configuration.routes;

import com.testlum.testing.framework.xml.XMLParsers;
import com.testlum.testing.model.global_config.HttpMethod;
import com.testlum.testing.model.global_config.Routes;
import com.testlum.testing.model.global_config.WebRoute;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebRoutesXmlTest {

    @TempDir
    private Path dir;

    private final XMLParsers parsers = new XMLParsers();

    @Test
    void webRoutesAreParsedNextToHttpRoutes() throws IOException {
        Routes routes = parse("""
                <web>
                    <route alias="PAYMENTS" method="POST" path="/api/payments" enabled="true"/>
                    <route alias="ORDER" path="/api/orders/{id}" enabled="false"/>
                </web>
                <http>
                    <route alias="STRIPE" path="/hooks/stripe" enabled="true"/>
                </http>
                """);

        List<WebRoute> web = routes.getWeb().getRoute();
        assertEquals(2, web.size());
        assertEquals("PAYMENTS", web.get(0).getAlias());
        assertEquals(HttpMethod.POST, web.get(0).getMethod());
        assertEquals("/api/payments", web.get(0).getPath());
        assertTrue(web.get(0).isEnabled());
        assertNull(web.get(1).getMethod());
        assertEquals("/api/orders/{id}", web.get(1).getPath());
        assertFalse(web.get(1).isEnabled());
        assertEquals("STRIPE", routes.getHttp().getRoute().get(0).getAlias());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/api/orders/{order_id}/items", "/files/{name}.json", "${PAYMENTS_PATH}",
            "/${VERSION}/payments"})
    void supportedPathIsParsed(final String path) throws IOException {
        assertEquals(path, parse(webRoute("path=\"" + path + "\"")).getWeb().getRoute().get(0).getPath());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "api/payments", "/api/*", "/api/**", "/api?page=1", "/api#top", "/{user}/{id}",
            "/api/{id:\\d+}", "/api/{*rest}", "/api/my orders", "/api\\orders"})
    void unsupportedPathIsRejected(final String path) {
        assertThrows(RuntimeException.class, () -> parse(webRoute("path=\"" + path + "\"")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"FETCH", "OPTIONS", "HEAD"})
    void unsupportedMethodIsRejected(final String method) {
        assertThrows(RuntimeException.class,
                () -> parse(webRoute("path=\"/api/payments\" method=\"" + method + "\"")));
    }

    @Test
    void pathIsRequired() {
        assertThrows(RuntimeException.class, () -> parse(webRoute("method=\"GET\"")));
    }

    @Test
    void matcherIsNotSupported() {
        assertThrows(RuntimeException.class, () -> parse("""
                <web>
                    <route alias="ORDER" path="/api/orders/{id}" enabled="true">
                        <matcher><byPathVar>id</byPathVar></matcher>
                    </route>
                </web>
                """));
    }

    private static String webRoute(final String attributes) {
        return "<web><route alias=\"PAYMENTS\" enabled=\"true\" " + attributes + "/></web>";
    }

    private Routes parse(final String groups) throws IOException {
        Path file = Files.writeString(dir.resolve("routes.xml"), """
                <routes xmlns="http://www.testlum.com/testing/model/global-config">
                %s
                </routes>
                """.formatted(groups));
        return parsers.forRoutes().process(file.toFile());
    }
}
