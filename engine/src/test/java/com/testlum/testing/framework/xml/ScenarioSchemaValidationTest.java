package com.testlum.testing.framework.xml;

import com.testlum.testing.model.scenario.Scenario;
import com.testlum.testing.model.scenario.Scroll;
import com.testlum.testing.model.scenario.Wait;
import com.testlum.testing.model.scenario.Web;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ScenarioSchemaValidationTest {

    private static final String COMMENT = "valid comment with min 10 chars";

    private XMLParser<Scenario> parser;

    @BeforeEach
    void setUp() {
        XMLParsers xmlParsers = new XMLParsers();
        parser = xmlParsers.forScenario();
    }

    private File createScenarioFile(final Path tempDir, final String commandsXml) throws IOException {
        String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<scenario xmlns=\"http://www.testlum.com/testing/model/scenario\">\n"
                + "    <overview>\n"
                + "        <name>Test Scenario</name>\n"
                + "        <description>Test scenario description min 10 chars</description>\n"
                + "    </overview>\n"
                + "    <settings/>\n"
                + commandsXml + "\n"
                + "</scenario>";
        Path file = tempDir.resolve("scenario.xml");
        Files.writeString(file, xml);
        return file.toFile();
    }

    @Test
    void acceptsScrollWithVariableReference(@TempDir final Path tempDir) throws IOException {
        File file = createScenarioFile(tempDir,
                "    <web comment=\"" + COMMENT + "\">\n"
                + "        <scroll comment=\"" + COMMENT + "\" type=\"page\" value=\"{{scroll_amount}}\"/>\n"
                + "    </web>");
        Scenario scenario = parser.process(file);
        assertNotNull(scenario);
        Web web = (Web) scenario.getCommands().get(0);
        Scroll scroll = (Scroll) web.getClickOrInputOrAssert().get(0);
        assertEquals("{{scroll_amount}}", scroll.getValue());
    }

    @Test
    void acceptsScrollWithDottedVariableReference(@TempDir final Path tempDir) throws IOException {
        File file = createScenarioFile(tempDir,
                "    <web comment=\"" + COMMENT + "\">\n"
                + "        <scroll comment=\"" + COMMENT + "\" type=\"page\" value=\"{{vars.scroll_value}}\"/>\n"
                + "    </web>");
        Scenario scenario = parser.process(file);
        assertNotNull(scenario);
        Web web = (Web) scenario.getCommands().get(0);
        Scroll scroll = (Scroll) web.getClickOrInputOrAssert().get(0);
        assertEquals("{{vars.scroll_value}}", scroll.getValue());
    }

    @Test
    void acceptsScrollWithNumericValues(@TempDir final Path tempDir) throws IOException {
        File file = createScenarioFile(tempDir,
                "    <web comment=\"" + COMMENT + "\">\n"
                + "        <scroll comment=\"" + COMMENT + "\" type=\"page\" value=\"500\"/>\n"
                + "        <scroll comment=\"" + COMMENT + "\" type=\"page\" value=\"-200\"/>\n"
                + "    </web>");
        Scenario scenario = parser.process(file);
        assertNotNull(scenario);
        Web web = (Web) scenario.getCommands().get(0);
        Scroll scroll1 = (Scroll) web.getClickOrInputOrAssert().get(0);
        Scroll scroll2 = (Scroll) web.getClickOrInputOrAssert().get(1);
        assertEquals("500", scroll1.getValue());
        assertEquals("-200", scroll2.getValue());
    }

    @Test
    void acceptsWaitWithVariables(@TempDir final Path tempDir) throws IOException {
        File file = createScenarioFile(tempDir,
                "    <wait comment=\"" + COMMENT + "\" time=\"{{wait.timeout}}\"/>\n"
                + "    <wait comment=\"" + COMMENT + "\" time=\"{{wait-sec}}\"/>\n"
                + "    <wait comment=\"" + COMMENT + "\" time=\"{{ wait_val }}\"/>\n"
                + "    <wait comment=\"" + COMMENT + "\" time=\"10\"/>");
        Scenario scenario = parser.process(file);
        assertNotNull(scenario);
        assertEquals(4, scenario.getCommands().size());
        assertEquals("{{wait.timeout}}", ((Wait) scenario.getCommands().get(0)).getTime());
        assertEquals("{{wait-sec}}", ((Wait) scenario.getCommands().get(1)).getTime());
        assertEquals("{{wait_val}}", ((Wait) scenario.getCommands().get(2)).getTime().replaceAll("\\s+", ""));
        assertEquals("10", ((Wait) scenario.getCommands().get(3)).getTime());
    }

    @Test
    void acceptsWaitAndScrollWithHyphenAndUnderscoreInVariableName(@TempDir final Path tempDir) throws IOException {
        File file = createScenarioFile(tempDir,
                "    <wait comment=\"" + COMMENT + "\" time=\"{{wait-time_1}}\"/>\n"
                + "    <wait comment=\"" + COMMENT + "\" time=\"{{inner_var-2}}\"/>\n"
                + "    <web comment=\"" + COMMENT + "\">\n"
                + "        <scroll comment=\"" + COMMENT + "\" type=\"page\" value=\"{{scroll-val_1}}\"/>\n"
                + "        <scroll comment=\"" + COMMENT + "\" type=\"page\" value=\"{{scroll_val-2}}\"/>\n"
                + "    </web>");
        Scenario scenario = parser.process(file);
        assertNotNull(scenario);
        assertEquals(3, scenario.getCommands().size());
    }

    @Test
    void rejectsWaitWithSpecialCharactersInVariableName(@TempDir final Path tempDir) throws IOException {
        File file = createScenarioFile(tempDir,
                "    <wait comment=\"" + COMMENT + "\" time=\"{{var#1}}\"/>");
        assertThrows(RuntimeException.class, () -> parser.process(file));
    }

    @Test
    void rejectsWaitWithDollarInVariableName(@TempDir final Path tempDir) throws IOException {
        File file = createScenarioFile(tempDir,
                "    <wait comment=\"" + COMMENT + "\" time=\"{{my$time}}\"/>");
        assertThrows(RuntimeException.class, () -> parser.process(file));
    }

    @Test
    void rejectsScrollWithSpecialCharactersInVariableName(@TempDir final Path tempDir) throws IOException {
        File file = createScenarioFile(tempDir,
                "    <web comment=\"" + COMMENT + "\">\n"
                + "        <scroll comment=\"" + COMMENT + "\" type=\"page\" value=\"{{my$#Var3}}\"/>\n"
                + "    </web>");
        assertThrows(RuntimeException.class, () -> parser.process(file));
    }

    @Test
    void rejectsInvalidScrollValue(@TempDir final Path tempDir) throws IOException {
        File file = createScenarioFile(tempDir,
                "    <web comment=\"" + COMMENT + "\">\n"
                + "        <scroll comment=\"" + COMMENT + "\" type=\"page\" value=\"invalid_string\"/>\n"
                + "    </web>");
        assertThrows(RuntimeException.class, () -> parser.process(file));
    }

    @Test
    void rejectsInvalidWaitTime(@TempDir final Path tempDir) throws IOException {
        File file = createScenarioFile(tempDir,
                "    <wait comment=\"" + COMMENT + "\" time=\"invalid_time\"/>");
        assertThrows(RuntimeException.class, () -> parser.process(file));
    }

    @Test
    void rejectsSendgridWithMultipartBody(@TempDir final Path tempDir) throws IOException {
        File file = createScenarioFile(tempDir,
                "    <sendgrid comment=\"" + COMMENT + "\" alias=\"DEFAULT\">\n"
                + "        <post endpoint=\"/mail/send\">\n"
                + "            <body>\n"
                + "                <multipart>\n"
                + "                    <param name=\"key\" data=\"value\"/>\n"
                + "                </multipart>\n"
                + "            </body>\n"
                + "        </post>\n"
                + "    </sendgrid>");
        assertThrows(RuntimeException.class, () -> parser.process(file));
    }

    @Test
    void rejectsElasticsearchWithMultipartBody(@TempDir final Path tempDir) throws IOException {
        File file = createScenarioFile(tempDir,
                "    <elasticsearch comment=\"" + COMMENT + "\" alias=\"DEFAULT\">\n"
                + "        <post endpoint=\"/index/_doc\">\n"
                + "            <body>\n"
                + "                <multipart>\n"
                + "                    <param name=\"key\" data=\"value\"/>\n"
                + "                </multipart>\n"
                + "            </body>\n"
                + "        </post>\n"
                + "    </elasticsearch>");
        assertThrows(RuntimeException.class, () -> parser.process(file));
    }

    @Test
    void acceptsSendgridWithRawBody(@TempDir final Path tempDir) throws IOException {
        File file = createScenarioFile(tempDir,
                "    <sendgrid comment=\"" + COMMENT + "\" alias=\"DEFAULT\">\n"
                + "        <post endpoint=\"/mail/send\">\n"
                + "            <body>\n"
                + "                <raw>{\"content\": \"test\"}</raw>\n"
                + "            </body>\n"
                + "        </post>\n"
                + "    </sendgrid>");
        Scenario scenario = parser.process(file);
        assertNotNull(scenario);
    }

    @Test
    void acceptsElasticsearchWithRawBody(@TempDir final Path tempDir) throws IOException {
        File file = createScenarioFile(tempDir,
                "    <elasticsearch comment=\"" + COMMENT + "\" alias=\"DEFAULT\">\n"
                + "        <post endpoint=\"/index/_doc\">\n"
                + "            <body>\n"
                + "                <raw>{\"title\": \"test\"}</raw>\n"
                + "            </body>\n"
                + "        </post>\n"
                + "    </elasticsearch>");
        Scenario scenario = parser.process(file);
        assertNotNull(scenario);
    }

    @Test
    void acceptsHttpWithMultipartBody(@TempDir final Path tempDir) throws IOException {
        File file = createScenarioFile(tempDir,
                "    <http comment=\"" + COMMENT + "\" alias=\"DEFAULT\">\n"
                + "        <post endpoint=\"/upload\">\n"
                + "            <response code=\"200\"/>\n"
                + "            <body>\n"
                + "                <multipart>\n"
                + "                    <param name=\"field\" data=\"value\"/>\n"
                + "                </multipart>\n"
                + "            </body>\n"
                + "        </post>\n"
                + "    </http>");
        Scenario scenario = parser.process(file);
        assertNotNull(scenario);
    }

    @Test
    void acceptsVarWithAlphanumericHyphenUnderscoreDotInName(@TempDir final Path tempDir) throws IOException {
        File file = createScenarioFile(tempDir,
                "    <var comment=\"" + COMMENT + "\" name=\"valid-var_1.name\">\n"
                + "        <constant value=\"1\"/>\n"
                + "    </var>\n"
                + "    <web comment=\"" + COMMENT + "\">\n"
                + "        <var comment=\"" + COMMENT + "\" name=\"web_var-2.val\">\n"
                + "            <constant value=\"2\"/>\n"
                + "        </var>\n"
                + "    </web>");
        Scenario scenario = parser.process(file);
        assertNotNull(scenario);
        assertEquals(2, scenario.getCommands().size());
    }

    @Test
    void rejectsVarWithSpecialCharactersInName(@TempDir final Path tempDir) throws IOException {
        File file = createScenarioFile(tempDir,
                "    <var comment=\"" + COMMENT + "\" name=\"my$#Var3\">\n"
                + "        <constant value=\"2\"/>\n"
                + "    </var>");
        assertThrows(RuntimeException.class, () -> parser.process(file));
    }

    @Test
    void rejectsVarWithSpacesInName(@TempDir final Path tempDir) throws IOException {
        File file = createScenarioFile(tempDir,
                "    <var comment=\"" + COMMENT + "\" name=\"my var\">\n"
                + "        <constant value=\"2\"/>\n"
                + "    </var>");
        assertThrows(RuntimeException.class, () -> parser.process(file));
    }

    @Test
    void rejectsWebVarWithSpecialCharactersInName(@TempDir final Path tempDir) throws IOException {
        File file = createScenarioFile(tempDir,
                "    <web comment=\"" + COMMENT + "\">\n"
                + "        <var comment=\"" + COMMENT + "\" name=\"web$var\">\n"
                + "            <constant value=\"2\"/>\n"
                + "        </var>\n"
                + "    </web>");
        assertThrows(RuntimeException.class, () -> parser.process(file));
    }

    @Test
    void rejectsNativeVarWithSpecialCharactersInName(@TempDir final Path tempDir) throws IOException {
        File file = createScenarioFile(tempDir,
                "    <native comment=\"" + COMMENT + "\">\n"
                + "        <var comment=\"" + COMMENT + "\" name=\"native#var\">\n"
                + "            <constant value=\"2\"/>\n"
                + "        </var>\n"
                + "    </native>");
        assertThrows(RuntimeException.class, () -> parser.process(file));
    }

    @Test
    void rejectsAiWithSpecialCharactersInName(@TempDir final Path tempDir) throws IOException {
        File file = createScenarioFile(tempDir,
                "    <ai comment=\"" + COMMENT + "\" name=\"ai$var\" prompt=\"hello\"/>");
        assertThrows(RuntimeException.class, () -> parser.process(file));
    }

    @Test
    void rejectsConditionWithSpecialCharactersInName(@TempDir final Path tempDir) throws IOException {
        File file = createScenarioFile(tempDir,
                "    <condition comment=\"" + COMMENT + "\" name=\"cond$var\" spel=\"1 == 1\"/>");
        assertThrows(RuntimeException.class, () -> parser.process(file));
    }

    @Test
    void rejectsFromPathWithSpecialCharactersInFromVar(@TempDir final Path tempDir) throws IOException {
        File file = createScenarioFile(tempDir,
                "    <var comment=\"" + COMMENT + "\" name=\"validVar\">\n"
                + "        <path value=\"/data\" fromVar=\"invalid$var\"/>\n"
                + "    </var>");
        assertThrows(RuntimeException.class, () -> parser.process(file));
    }

    @Test
    void acceptsValidFileNamesAcrossCommands(@TempDir final Path tempDir) throws IOException {
        File file = createScenarioFile(tempDir,
                "    <var comment=\"" + COMMENT + "\" name=\"fileVar\">\n"
                + "        <file fileName=\"data-1_v2.0.json\"/>\n"
                + "    </var>\n"
                + "    <var comment=\"" + COMMENT + "\" name=\"pathVar\">\n"
                + "        <path value=\"$.id\" fromFile=\"response-1_0.json\"/>\n"
                + "    </var>\n"
                + "    <var comment=\"" + COMMENT + "\" name=\"dynVar\">\n"
                + "        <file fileName=\"{{dynamic_file.name}}\"/>\n"
                + "    </var>\n"
                + "    <web comment=\"" + COMMENT + "\">\n"
                + "        <image comment=\"" + COMMENT + "\" file=\"screen-shot_1.2.png\">\n"
                + "            <fullScreen/>\n"
                + "        </image>\n"
                + "        <image comment=\"" + COMMENT + "\" file=\"img_{{step_1}}.PNG\">\n"
                + "            <fullScreen/>\n"
                + "        </image>\n"
                + "        <javascript comment=\"" + COMMENT + "\" file=\"helper-v1.0.js\"/>\n"
                + "    </web>\n"
                + "    <repeat comment=\"" + COMMENT + "\" variations=\"var-data_1.2.csv\">\n"
                + "        <wait comment=\"" + COMMENT + "\" time=\"1\"/>\n"
                + "    </repeat>\n"
                + "    <migrate comment=\"" + COMMENT + "\" name=\"POSTGRES\">\n"
                + "        <dataset>seed-data_v1.0.sql</dataset>\n"
                + "    </migrate>\n"
                + "    <http comment=\"" + COMMENT + "\" alias=\"DEFAULT\">\n"
                + "        <post endpoint=\"/upload\">\n"
                + "            <response code=\"200\"/>\n"
                + "            <body>\n"
                + "                <multipart>\n"
                + "                    <file name=\"doc\" fileName=\"attach-1_0.pdf\"/>\n"
                + "                </multipart>\n"
                + "            </body>\n"
                + "        </post>\n"
                + "    </http>");
        Scenario scenario = parser.process(file);
        assertNotNull(scenario);
    }

    @Test
    void acceptsSettingsVariationsWithDotsAndHyphens(@TempDir final Path tempDir) throws IOException {
        String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<scenario xmlns=\"http://www.testlum.com/testing/model/scenario\">\n"
                + "    <overview>\n"
                + "        <name>Test Scenario</name>\n"
                + "        <description>Test scenario description min 10 chars</description>\n"
                + "    </overview>\n"
                + "    <settings>\n"
                + "        <variations>test-data_v1.2.csv</variations>\n"
                + "    </settings>\n"
                + "    <wait comment=\"" + COMMENT + "\" time=\"1\"/>\n"
                + "</scenario>";
        Path file = tempDir.resolve("scenario.xml");
        Files.writeString(file, xml);
        Scenario scenario = parser.process(file.toFile());
        assertNotNull(scenario);
    }

    @Test
    void rejectsImageFileWithSpacesOrSpecialCharacters(@TempDir final Path tempDir) throws IOException {
        File withSpace = createScenarioFile(tempDir,
                "    <web comment=\"" + COMMENT + "\">\n"
                + "        <image comment=\"" + COMMENT + "\" file=\"my image.png\">\n"
                + "            <fullScreen/>\n"
                + "        </image>\n"
                + "    </web>");
        assertThrows(RuntimeException.class, () -> parser.process(withSpace));

        File withSpecial = createScenarioFile(tempDir,
                "    <web comment=\"" + COMMENT + "\">\n"
                + "        <image comment=\"" + COMMENT + "\" file=\"img$1.png\">\n"
                + "            <fullScreen/>\n"
                + "        </image>\n"
                + "    </web>");
        assertThrows(RuntimeException.class, () -> parser.process(withSpecial));
    }

    @Test
    void rejectsFromFileAndFromPathWithSpecialCharacters(@TempDir final Path tempDir) throws IOException {
        File fromFile = createScenarioFile(tempDir,
                "    <var comment=\"" + COMMENT + "\" name=\"v1\">\n"
                + "        <file fileName=\"bad file#1.txt\"/>\n"
                + "    </var>");
        assertThrows(RuntimeException.class, () -> parser.process(fromFile));

        File fromPath = createScenarioFile(tempDir,
                "    <var comment=\"" + COMMENT + "\" name=\"v2\">\n"
                + "        <path value=\"/a\" fromFile=\"bad$file.xml\"/>\n"
                + "    </var>");
        assertThrows(RuntimeException.class, () -> parser.process(fromPath));
    }

    @Test
    void rejectsMultipartDatasetAndJavascriptWithInvalidFileNames(@TempDir final Path tempDir) throws IOException {
        File multipart = createScenarioFile(tempDir,
                "    <http comment=\"" + COMMENT + "\" alias=\"DEFAULT\">\n"
                + "        <post endpoint=\"/upload\">\n"
                + "            <response code=\"200\"/>\n"
                + "            <body>\n"
                + "                <multipart>\n"
                + "                    <file name=\"doc\" fileName=\"bad file.pdf\"/>\n"
                + "                </multipart>\n"
                + "            </body>\n"
                + "        </post>\n"
                + "    </http>");
        assertThrows(RuntimeException.class, () -> parser.process(multipart));

        File migrate = createScenarioFile(tempDir,
                "    <migrate comment=\"" + COMMENT + "\" name=\"POSTGRES\">\n"
                + "        <dataset>seed$data.sql</dataset>\n"
                + "    </migrate>");
        assertThrows(RuntimeException.class, () -> parser.process(migrate));

        File js = createScenarioFile(tempDir,
                "    <web comment=\"" + COMMENT + "\">\n"
                + "        <javascript comment=\"" + COMMENT + "\" file=\"my script.js\"/>\n"
                + "    </web>");
        assertThrows(RuntimeException.class, () -> parser.process(js));
    }

    @Test
    void rejectsDotOnlyFileNamesAndInvalidCsvNames(@TempDir final Path tempDir) throws IOException {
        File dotOnly = createScenarioFile(tempDir,
                "    <var comment=\"" + COMMENT + "\" name=\"v1\">\n"
                + "        <file fileName=\"..\"/>\n"
                + "    </var>");
        assertThrows(RuntimeException.class, () -> parser.process(dotOnly));

        File badCsv = createScenarioFile(tempDir,
                "    <repeat comment=\"" + COMMENT + "\" variations=\"bad file.csv\">\n"
                + "        <wait comment=\"" + COMMENT + "\" time=\"1\"/>\n"
                + "    </repeat>");
        assertThrows(RuntimeException.class, () -> parser.process(badCsv));
    }

    @Test
    void acceptsShellFileWithArgumentsAndRejectsInvalidScriptName(@TempDir final Path tempDir) throws IOException {
        File validShell = createScenarioFile(tempDir,
                "    <shell comment=\"" + COMMENT + "\">\n"
                + "        <shellFile>self-test.sh success</shellFile>\n"
                + "        <shellFile>{{script_file}} {{arg_1}} {{arg_2}}</shellFile>\n"
                + "    </shell>");
        Scenario scenario = parser.process(validShell);
        assertNotNull(scenario);

        File invalidShell = createScenarioFile(tempDir,
                "    <shell comment=\"" + COMMENT + "\">\n"
                + "        <shellFile>bad$script.sh success</shellFile>\n"
                + "    </shell>");
        assertThrows(RuntimeException.class, () -> parser.process(invalidShell));
    }
}
