/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql.traits;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import software.amazon.smithy.model.SourceException;
import software.amazon.smithy.model.node.Node;
import software.amazon.smithy.model.shapes.ShapeId;
import software.amazon.smithy.model.traits.TraitFactory;

public class CrudTraitTest {

    private static final ShapeId TARGET = ShapeId.from("com.example#CreateThing");

    @ParameterizedTest
    @CsvSource({"create, CREATE", "get, GET", "update, UPDATE", "upsert, UPSERT"})
    public void loadsEachMode(String wireValue, CrudMode expected) {
        TraitFactory factory = TraitFactory.createServiceFactory();
        Node node = Node.parse("{\"name\": \"things\", \"mode\": \"" + wireValue + "\"}");
        CrudTrait crudTrait = (CrudTrait) factory.createTrait(CrudTrait.ID, TARGET, node).get();

        assertThat(crudTrait.getName(), equalTo("things"));
        assertThat(crudTrait.getMode(), is(expected));
    }

    @Test
    public void rejectsUnknownMode() {
        TraitFactory factory = TraitFactory.createServiceFactory();
        assertThrows(SourceException.class,
                () -> factory.createTrait(CrudTrait.ID,
                        TARGET,
                        Node.parse("{\"name\": \"things\", \"mode\": \"delete\"}")));
    }

    @Test
    public void rejectsMissingMode() {
        TraitFactory factory = TraitFactory.createServiceFactory();
        assertThrows(RuntimeException.class,
                () -> factory.createTrait(CrudTrait.ID, TARGET, Node.parse("{\"name\": \"things\"}")));
    }

    @Test
    public void roundTripsThroughNode() {
        CrudTrait trait = CrudTrait.builder().name("things").mode(CrudMode.UPSERT).build();
        CrudTrait deserialized = (CrudTrait) CrudTrait.builder().fromNode(trait.toNode()).build();

        assertThat(deserialized.getName(), equalTo(trait.getName()));
        assertThat(deserialized.getMode(), equalTo(trait.getMode()));
    }

    @Test
    public void crudModeFromValueRejectsUnknown() {
        assertThrows(SourceException.class, () -> CrudMode.fromValue("nope"));
        assertThat(CrudMode.fromValue("upsert"), is(CrudMode.UPSERT));
        assertThat(CrudMode.CREATE.getValue(), equalTo("create"));
    }

    @Test
    public void onDeleteFromValueRejectsUnknown() {
        assertThrows(SourceException.class, () -> OnDelete.fromValue("nope"));
        assertThat(OnDelete.fromValue("setNull"), is(OnDelete.SET_NULL));
        assertThat(OnDelete.RESTRICT.getValue(), equalTo("restrict"));
    }
}
