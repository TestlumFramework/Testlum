package com.testlum.testing.framework.schema;

import org.apache.xerces.xs.XSAnnotation;
import org.apache.xerces.xs.XSAttributeUse;
import org.apache.xerces.xs.XSComplexTypeDefinition;
import org.apache.xerces.xs.XSConstants;
import org.apache.xerces.xs.XSElementDeclaration;
import org.apache.xerces.xs.XSModelGroup;
import org.apache.xerces.xs.XSObjectList;
import org.apache.xerces.xs.XSParticle;
import org.apache.xerces.xs.XSTerm;

import java.util.List;
import java.util.stream.Stream;

record SchemaType(XSComplexTypeDefinition definition) {

    private static final String COMMAND_BASE_TYPE = "abstractCommand";

    String name() {
        return definition.getName();
    }

    boolean isCommand() {
        return definition.derivedFrom(definition.getNamespace(), COMMAND_BASE_TYPE,
                (short) (XSConstants.DERIVATION_EXTENSION | XSConstants.DERIVATION_RESTRICTION));
    }

    boolean isDescribed() {
        return annotations().anyMatch(SchemaAnnotation::hasDescription);
    }

    List<String> examples() {
        return annotations().flatMap(annotation -> annotation.examples().stream()).toList();
    }

    boolean isCheck() {
        return annotations().anyMatch(SchemaAnnotation::isCheck);
    }

    Stream<SchemaMember> members() {
        Stream<SchemaMember> attributes = stream(definition.getAttributeUses(), XSAttributeUse.class)
                .map(use -> SchemaMember.of(use.getAttrDeclaration()));
        return Stream.concat(attributes, elements().map(SchemaMember::of));
    }

    List<String> undescribedAttributes() {
        return stream(definition.getAttributeUses(), XSAttributeUse.class)
                .map(XSAttributeUse::getAttrDeclaration)
                .filter(attribute -> !hasDescription(attribute.getAnnotation()))
                .map(attribute -> attribute.getName())
                .toList();
    }

    List<String> undescribedElements() {
        return elements()
                .filter(element -> nestedType(element).isEmpty())
                .filter(element -> !hasDescription(element.getAnnotation()))
                .map(XSElementDeclaration::getName)
                .distinct()
                .toList();
    }

    Stream<XSElementDeclaration> elements() {
        return elementsOf(definition.getParticle());
    }

    List<SchemaType> nestedTypes() {
        return elements().flatMap(element -> nestedType(element).stream()).distinct().toList();
    }

    static List<SchemaType> nestedType(final XSElementDeclaration element) {
        return element.getTypeDefinition() instanceof XSComplexTypeDefinition type && !type.getAnonymous()
                ? List.of(new SchemaType(type)) : List.of();
    }

    private Stream<SchemaAnnotation> annotations() {
        return stream(definition.getAnnotations(), XSAnnotation.class).map(SchemaAnnotation::new);
    }

    private static boolean hasDescription(final XSAnnotation annotation) {
        return annotation != null && new SchemaAnnotation(annotation).hasDescription();
    }

    private static Stream<XSElementDeclaration> elementsOf(final XSParticle particle) {
        return particle == null ? Stream.empty() : elementsOf(particle.getTerm());
    }

    private static Stream<XSElementDeclaration> elementsOf(final XSTerm term) {
        if (term instanceof XSElementDeclaration element) {
            return Stream.of(element);
        }
        return term instanceof XSModelGroup group
                ? stream(group.getParticles(), XSParticle.class).flatMap(SchemaType::elementsOf) : Stream.empty();
    }

    private static <T> Stream<T> stream(final XSObjectList list, final Class<T> itemType) {
        return Stream.of(list.toArray()).map(itemType::cast);
    }
}
