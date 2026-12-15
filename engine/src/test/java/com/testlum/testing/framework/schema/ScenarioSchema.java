package com.testlum.testing.framework.schema;

import org.apache.xerces.impl.xs.XSImplementationImpl;
import org.apache.xerces.xs.XSComplexTypeDefinition;
import org.apache.xerces.xs.XSElementDeclaration;
import org.apache.xerces.xs.XSModel;

import java.net.URL;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

final class ScenarioSchema {

    static final String NAMESPACE = "http://www.testlum.com/testing/model/scenario";

    private static final String LOCATION = "/schema/scenario.xsd";
    private static final String ROOT_ELEMENT = "scenario";

    private final Map<String, SchemaType> types = new TreeMap<>();

    ScenarioSchema() {
        XSModel model = new XSImplementationImpl().createXSLoader(null).loadURI(location().toString());
        collect(rootType(model).nestedTypes());
    }

    static URL location() {
        return ScenarioSchema.class.getResource(LOCATION);
    }

    Collection<SchemaType> types() {
        return types.values();
    }

    List<SchemaType> commands() {
        return types().stream().filter(SchemaType::isCommand).toList();
    }

    List<SchemaType> parentsOf(final SchemaType type) {
        return types().stream().filter(parent -> parent.nestedTypes().contains(type)).toList();
    }

    private static SchemaType rootType(final XSModel model) {
        XSElementDeclaration root = model.getElementDeclaration(ROOT_ELEMENT, NAMESPACE);
        return new SchemaType((XSComplexTypeDefinition) root.getTypeDefinition());
    }

    private void collect(final List<SchemaType> roots) {
        Deque<SchemaType> queue = new ArrayDeque<>(roots);
        while (!queue.isEmpty()) {
            SchemaType type = queue.remove();
            if (types.putIfAbsent(type.name(), type) == null) {
                queue.addAll(type.nestedTypes());
            }
        }
    }
}
