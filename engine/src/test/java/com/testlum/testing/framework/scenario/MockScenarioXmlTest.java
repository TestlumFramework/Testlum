package com.testlum.testing.framework.scenario;

import com.testlum.testing.framework.xml.XMLParsers;
import com.testlum.testing.model.scenario.Mock;
import com.testlum.testing.model.scenario.Repeat;
import com.testlum.testing.model.scenario.Scenario;
import com.testlum.testing.model.scenario.Webhook;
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

class MockScenarioXmlTest {

    private static final String HEADER = """
            <?xml version="1.0" encoding="UTF-8"?>
            <scenario xmlns="http://www.testlum.com/testing/model/scenario">
                <overview>
                    <description>Pay for the order with a mocked bank</description>
                    <name>Mocked bank</name>
                </overview>
                <settings/>
            """;

    @TempDir
    private Path dir;

    @Test
    void mockIsParsedInTheScenarioAndInRepeat() throws IOException {
        Scenario scenario = parse("""
                    <mock alias="BANK" method="POST" matchValue="{{cardNumber}}" comment="Bank approves the card">
                        <response status="200" file="bank_approved.json">
                            <header name="X-Bank-Id" value="7"/>
                        </response>
                    </mock>
                    <repeat times="2" comment="Bank declines every retry">
                        <mock alias="BANK" comment="Bank declines">
                            <response status="402">
                                <header name="Retry-After" value="1"/>
                                <body><![CDATA[{"status": "DECLINED", "card": "{{cardNumber}}"}]]></body>
                            </response>
                        </mock>
                    </repeat>
                    <webhook alias="BANK" matchValue="{{cardNumber}}" timeout="5" comment="Bank got the payment"/>
                """);

        Mock approve = assertInstanceOf(Mock.class, scenario.getCommands().get(0));
        assertEquals("BANK", approve.getAlias());
        assertEquals("POST", approve.getMethod());
        assertEquals("{{cardNumber}}", approve.getMatchValue());
        assertEquals(200, approve.getResponse().getStatus());
        assertEquals("bank_approved.json", approve.getResponse().getFile());
        assertEquals("X-Bank-Id", approve.getResponse().getHeader().get(0).getName());

        Repeat repeat = assertInstanceOf(Repeat.class, scenario.getCommands().get(1));
        Mock decline = assertInstanceOf(Mock.class, repeat.getCommands().get(0));
        assertNull(decline.getMethod());
        assertNull(decline.getMatchValue());
        assertEquals(402, decline.getResponse().getStatus());
        assertEquals("{\"status\": \"DECLINED\", \"card\": \"{{cardNumber}}\"}", decline.getResponse().getBody());
        assertNull(decline.getResponse().getFile());
        assertInstanceOf(Webhook.class, scenario.getCommands().get(2));
    }

    @Test
    void responseIsRequired() {
        assertThrows(RuntimeException.class, () -> parse("""
                    <mock alias="BANK" method="POST" comment="No response"/>
                """));
    }

    @Test
    void bodyGoesAfterTheHeaders() {
        assertThrows(RuntimeException.class, () -> parse("""
                    <mock alias="BANK" comment="Body before header">
                        <response>
                            <body>ok</body>
                            <header name="X-Bank-Id" value="7"/>
                        </response>
                    </mock>
                """));
    }

    @Test
    void unknownMethodIsRejected() {
        assertThrows(RuntimeException.class, () -> parse("""
                    <mock alias="BANK" method="FETCH" comment="Unknown method">
                        <response/>
                    </mock>
                """));
    }

    @Test
    void requestIsChosenOnlyByTheRouteMethodAndMatchValue() {
        assertThrows(RuntimeException.class, () -> parse("""
                    <mock alias="BANK" path="/v1/payments" comment="Path">
                        <response/>
                    </mock>
                """));
        assertThrows(RuntimeException.class, () -> parse("""
                    <mock alias="BANK" comment="Request block">
                        <request method="POST"/>
                        <response/>
                    </mock>
                """));
    }

    @Test
    void matchValueCannotBeEmpty() {
        assertThrows(RuntimeException.class, () -> parse("""
                    <mock alias="BANK" matchValue="" comment="Empty match value">
                        <response/>
                    </mock>
                """));
    }

    private Scenario parse(final String commands) throws IOException {
        File file = dir.resolve("scenario.xml").toFile();
        Files.writeString(file.toPath(), HEADER + commands + "</scenario>\n", StandardCharsets.UTF_8);
        return new XMLParsers().forScenario().process(file);
    }
}
