package com.testlum.testing.framework.schema;

import org.apache.xerces.xs.XSAnnotation;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

final class SchemaAnnotation {

    private static final String EXAMPLE_SOURCE = "testlum:example";
    private static final String CHECK_SOURCE = "testlum:check";

    private final Document content;

    SchemaAnnotation(final XSAnnotation annotation) {
        this.content = newDocument();
        annotation.writeAnnotation(content, XSAnnotation.W3C_DOM_DOCUMENT);
    }

    boolean hasDescription() {
        return elements("documentation").anyMatch(element -> !element.getTextContent().isBlank());
    }

    List<String> examples() {
        return notes(EXAMPLE_SOURCE).map(Element::getTextContent).toList();
    }

    boolean isCheck() {
        return notes(CHECK_SOURCE).findAny().isPresent();
    }

    private Stream<Element> notes(final String source) {
        return elements("appinfo").filter(element -> source.equals(element.getAttribute("source")));
    }

    private Stream<Element> elements(final String name) {
        NodeList nodes = content.getElementsByTagNameNS(XMLConstants.W3C_XML_SCHEMA_NS_URI, name);
        return IntStream.range(0, nodes.getLength()).mapToObj(nodes::item).map(Element.class::cast);
    }

    private static Document newDocument() {
        try {
            return DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
        } catch (ParserConfigurationException e) {
            throw new IllegalStateException(e);
        }
    }
}
