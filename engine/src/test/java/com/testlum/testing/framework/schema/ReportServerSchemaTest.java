package com.testlum.testing.framework.schema;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.xml.sax.SAXException;

import javax.xml.XMLConstants;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import java.io.IOException;
import java.io.StringReader;
import java.net.URL;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReportServerSchemaTest {

    private static final String VALID_URL = "http://localhost:8084";
    private static final String VALID_HOST = "localhost";
    private static final String VALID_PORT = "5672";
    private static final String VALID_VIRTUAL_HOST = "/";
    private static final String CONFIG = """
            <globalTestConfiguration xmlns="http://www.testlum.com/testing/model/global-config">
                <stopScenarioOnFailure>false</stopScenarioOnFailure>
                <stopIfInvalidScenario>false</stopIfInvalidScenario>
                <delayBetweenScenarioRuns seconds="1" enabled="false"/>
                <runScenariosByTag enabled="false"><tag name="smoke" enabled="true"/></runScenariosByTag>
                <report projectName="Demo">
                    <testlumReportServer>
                        <serverUrl>%s</serverUrl>
                        <apiKey>key</apiKey>
                        <rabbitConfig>
                            <host>%s</host>
                            <port>%s</port>
                            <username>guest</username>
                            <password>guest</password>
                            <virtualHost>%s</virtualHost>
                        </rabbitConfig>
                    </testlumReportServer>
                </report>
                <environments><env folder="dev" enabled="true"/></environments>
            </globalTestConfiguration>""";

    private static Schema schema;

    @BeforeAll
    static void loadSchema() throws SAXException {
        URL url = ReportServerSchemaTest.class.getClassLoader().getResource("schema/global-config.xsd");
        schema = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI).newSchema(url);
    }

    @Test
    void acceptsTheBaselineConfig() {
        assertTrue(isValid(VALID_URL, VALID_HOST, VALID_PORT, VALID_VIRTUAL_HOST));
    }

    @Test
    void rejectsServerUrlWithSpaceInside() {
        assertFalse(isValid("http://local host:8084", VALID_HOST, VALID_PORT, VALID_VIRTUAL_HOST));
    }

    @Test
    void rejectsServerUrlPaddedWithWhitespace() {
        assertFalse(isValid("\n  http://localhost:8084\n", VALID_HOST, VALID_PORT, VALID_VIRTUAL_HOST));
    }

    @Test
    void acceptsServerUrlPlaceholder() {
        assertTrue(isValid("${REPORT_URL}/api", VALID_HOST, VALID_PORT, VALID_VIRTUAL_HOST));
    }

    @Test
    void acceptsHostWithUnderscore() {
        assertTrue(isValid(VALID_URL, "rabbit_mq", VALID_PORT, VALID_VIRTUAL_HOST));
        assertTrue(isValid(VALID_URL, "_rabbit.my_net", VALID_PORT, VALID_VIRTUAL_HOST));
    }

    @Test
    void acceptsHostStartingWithDigitAndIpAddress() {
        assertTrue(isValid(VALID_URL, "3scale.local", VALID_PORT, VALID_VIRTUAL_HOST));
        assertTrue(isValid(VALID_URL, "192.168.0.1", VALID_PORT, VALID_VIRTUAL_HOST));
    }

    @Test
    void rejectsHostWithHyphenOrDotOnTheEdge() {
        assertFalse(isValid(VALID_URL, "-rabbit", VALID_PORT, VALID_VIRTUAL_HOST));
        assertFalse(isValid(VALID_URL, "rabbit-", VALID_PORT, VALID_VIRTUAL_HOST));
        assertFalse(isValid(VALID_URL, "rabbit.", VALID_PORT, VALID_VIRTUAL_HOST));
        assertFalse(isValid(VALID_URL, "rabbit mq", VALID_PORT, VALID_VIRTUAL_HOST));
    }

    @Test
    void acceptsEmptyPortAndVirtualHost() {
        assertTrue(isValid(VALID_URL, VALID_HOST, "", ""));
    }

    @Test
    void rejectsBlankVirtualHost() {
        assertFalse(isValid(VALID_URL, VALID_HOST, VALID_PORT, " "));
    }

    private static boolean isValid(final String url, final String host, final String port, final String virtualHost) {
        String xml = String.format(CONFIG, url, host, port, virtualHost);
        try {
            schema.newValidator().validate(new StreamSource(new StringReader(xml)));
            return true;
        } catch (SAXException | IOException e) {
            return false;
        }
    }
}
