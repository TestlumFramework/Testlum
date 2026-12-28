package com.testlum.testing.framework.scenario;

import com.testlum.testing.framework.xml.XMLParsers;
import com.testlum.testing.model.scenario.Scenario;
import com.testlum.testing.model.scenario.Web;
import com.testlum.testing.model.scenario.WebMock;
import com.testlum.testing.model.scenario.WebRepeat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WebMockScenarioXmlTest {

    private static final String HEADER = """
            <?xml version="1.0" encoding="UTF-8"?>
            <scenario xmlns="http://www.testlum.com/testing/model/scenario">
                <overview>
                    <description>Pay for the order with a mocked backend</description>
                    <name>Mocked backend</name>
                </overview>
                <settings/>
            """;

    @TempDir
    private Path dir;

    @Test
    void webMockIsParsedInWebAndInItsRepeat() throws IOException {
        Web web = parseWeb("""
                    <webMock alias="PAYMENTS" comment="Payment service is down">
                        <response status="503" file="payment_error.json">
                            <header name="Retry-After" value="1"/>
                        </response>
                    </webMock>
                    <repeat times="2" comment="Order is shipped">
                        <webMock alias="ORDER" matchValue="{{orderId}}" comment="Order is shipped">
                            <response><body><![CDATA[{"id": "{{orderId}}"}]]></body></response>
                        </webMock>
                    </repeat>
                """);

        WebMock payments = assertInstanceOf(WebMock.class, web.getClickOrInputOrAssert().get(0));
        assertEquals("PAYMENTS", payments.getAlias());
        assertNull(payments.getMatchValue());
        assertEquals(503, payments.getResponse().getStatus());
        assertEquals("payment_error.json", payments.getResponse().getFile());
        assertEquals("Retry-After", payments.getResponse().getHeader().get(0).getName());

        WebRepeat repeat = assertInstanceOf(WebRepeat.class, web.getClickOrInputOrAssert().get(1));
        WebMock order = assertInstanceOf(WebMock.class, repeat.getClickOrInputOrAssert().get(0));
        assertEquals("{{orderId}}", order.getMatchValue());
        assertEquals(200, order.getResponse().getStatus());
        assertEquals("{\"id\": \"{{orderId}}\"}", order.getResponse().getBody());
    }

    @Test
    void aliasAndResponseAreRequired() {
        assertThrows(RuntimeException.class, () -> parseWeb("""
                    <webMock comment="Without an alias"><response/></webMock>
                """));
        assertThrows(RuntimeException.class, () -> parseWeb("""
                    <webMock alias="PAYMENTS" comment="Without a response"/>
                """));
    }

    @Test
    void requestIsDescribedOnlyByTheRoute() {
        assertThrows(RuntimeException.class, () -> parseWeb("""
                    <webMock alias="PAYMENTS" path="/api/payments" comment="With a path"><response/></webMock>
                """));
        assertThrows(RuntimeException.class, () -> parseWeb("""
                    <webMock alias="PAYMENTS" method="POST" comment="With a method"><response/></webMock>
                """));
    }

    @Test
    void webMockIsAllowedOnlyInWeb() {
        String webMock = "<webMock alias=\"PAYMENTS\" comment=\"Payment service\"><response/></webMock>";

        assertThrows(RuntimeException.class, () -> parse(webMock));
        assertThrows(RuntimeException.class, () -> parse(
                "<mobilebrowser comment=\"Pay in a mobile browser\">" + webMock + "</mobilebrowser>"));
    }

    private Web parseWeb(final String commands) throws IOException {
        Scenario scenario = parse("<web comment=\"Pay for the order\">" + commands + "</web>");
        return assertInstanceOf(Web.class, scenario.getCommands().get(0));
    }

    private Scenario parse(final String commands) throws IOException {
        File file = dir.resolve("scenario.xml").toFile();
        Files.writeString(file.toPath(), HEADER + commands + "</scenario>\n", StandardCharsets.UTF_8);
        return new XMLParsers().forScenario().process(file);
    }
}
