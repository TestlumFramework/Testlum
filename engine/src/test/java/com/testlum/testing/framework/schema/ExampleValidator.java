package com.testlum.testing.framework.schema;

import org.apache.xerces.xs.XSElementDeclaration;
import org.xml.sax.SAXException;

import javax.xml.XMLConstants;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import java.io.IOException;
import java.io.StringReader;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Validates an example on its own, without a scenario around it. For that it extends the scenario schema with
 * a root element per command type, which accepts the type under every tag name the schema gives it.
 */
final class ExampleValidator {

    private static final String ROOT_PREFIX = "example-of-";
    private static final String SCHEMA_TEMPLATE = """
            <x:schema xmlns:x="http://www.w3.org/2001/XMLSchema" xmlns:tns="%1$s" targetNamespace="%1$s"
                      elementFormDefault="qualified">
                <x:include schemaLocation="%2$s"/>
                %3$s
            </x:schema>""";
    private static final String ROOT_TEMPLATE = """
            <x:element name="%s"><x:complexType><x:choice>%s</x:choice></x:complexType></x:element>""";
    private static final String TAG_TEMPLATE = "<x:element name=\"%s\" type=\"tns:%s\"/>";

    private final ScenarioSchema scenarioSchema;
    private final Schema exampleSchema;

    ExampleValidator(final ScenarioSchema scenarioSchema) throws SAXException {
        this.scenarioSchema = scenarioSchema;
        this.exampleSchema = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI)
                .newSchema(new StreamSource(new StringReader(schemaText())));
    }

    Optional<String> findError(final SchemaType type, final String example) {
        String root = ROOT_PREFIX + type.name();
        String xml = "<%1$s xmlns=\"%2$s\">%3$s</%1$s>".formatted(root, ScenarioSchema.NAMESPACE, example);
        try {
            exampleSchema.newValidator().validate(new StreamSource(new StringReader(xml)));
            return Optional.empty();
        } catch (SAXException | IOException e) {
            return Optional.of(e.getMessage());
        }
    }

    private String schemaText() {
        String roots = scenarioSchema.commands().stream().map(this::rootElement).collect(Collectors.joining());
        return SCHEMA_TEMPLATE.formatted(ScenarioSchema.NAMESPACE, ScenarioSchema.location(), roots);
    }

    private String rootElement(final SchemaType type) {
        String tags = scenarioSchema.types().stream()
                .flatMap(SchemaType::elements)
                .filter(element -> SchemaType.nestedType(element).contains(type))
                .map(XSElementDeclaration::getName)
                .distinct()
                .map(tag -> TAG_TEMPLATE.formatted(tag, type.name()))
                .collect(Collectors.joining());
        return ROOT_TEMPLATE.formatted(ROOT_PREFIX + type.name(), tags);
    }
}
