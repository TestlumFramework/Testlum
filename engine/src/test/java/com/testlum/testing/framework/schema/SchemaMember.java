package com.testlum.testing.framework.schema;

import org.apache.xerces.xs.XSAnnotation;
import org.apache.xerces.xs.XSAttributeDeclaration;
import org.apache.xerces.xs.XSConstants;
import org.apache.xerces.xs.XSElementDeclaration;
import org.apache.xerces.xs.XSTypeDefinition;

/**
 * An attribute or a nested element of a type, own or inherited.
 */
record SchemaMember(String name, XSAnnotation annotation, XSTypeDefinition type) {

    private static final String EXPECTED_FILE_TYPE = "expectedPattern";

    static SchemaMember of(final XSAttributeDeclaration attribute) {
        return new SchemaMember("@" + attribute.getName(), attribute.getAnnotation(), attribute.getTypeDefinition());
    }

    static SchemaMember of(final XSElementDeclaration element) {
        return new SchemaMember("/" + element.getName(), element.getAnnotation(), element.getTypeDefinition());
    }

    boolean isExpectation() {
        return annotation != null && new SchemaAnnotation(annotation).isCheck();
    }

    boolean isExpectedFile() {
        return type.derivedFrom(ScenarioSchema.NAMESPACE, EXPECTED_FILE_TYPE, XSConstants.DERIVATION_RESTRICTION);
    }
}
