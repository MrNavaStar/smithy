/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql.traits;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import software.amazon.smithy.model.SourceException;
import software.amazon.smithy.model.node.Node;
import software.amazon.smithy.model.shapes.ShapeId;
import software.amazon.smithy.model.traits.Trait;
import software.amazon.smithy.model.traits.TraitFactory;

public class ColumnTraitTest {

    private static final ShapeId TARGET = ShapeId.from("com.example#Thing$member");

    @Test
    public void loadsEmptyTrait() {
        TraitFactory factory = TraitFactory.createServiceFactory();
        Optional<Trait> trait = factory.createTrait(ColumnTrait.ID, TARGET, Node.parse("{}"));

        assertThat(trait.isPresent(), is(true));
        ColumnTrait columnTrait = (ColumnTrait) trait.get();
        assertThat(columnTrait.getName().isPresent(), is(false));
        assertThat(columnTrait.getSqlType().isPresent(), is(false));
    }

    @Test
    public void loadsAllMembers() {
        TraitFactory factory = TraitFactory.createServiceFactory();
        Node node = Node.parse("{\"name\": \"full_name\", \"sqlType\": \"varchar(64)\"}");
        ColumnTrait columnTrait = (ColumnTrait) factory.createTrait(ColumnTrait.ID, TARGET, node).get();

        assertThat(columnTrait.getName().get(), equalTo("full_name"));
        assertThat(columnTrait.getSqlType().get(), equalTo("varchar(64)"));
    }

    @Test
    public void rejectsEmptyName() {
        TraitFactory factory = TraitFactory.createServiceFactory();
        assertThrows(SourceException.class,
                () -> factory.createTrait(ColumnTrait.ID, TARGET, Node.parse("{\"name\": \"\"}")));
    }

    @Test
    public void roundTripsThroughNode() {
        ColumnTrait trait = ColumnTrait.builder().name("full_name").sqlType("varchar(64)").build();
        ColumnTrait deserialized = (ColumnTrait) ColumnTrait.builder().fromNode(trait.toNode()).build();

        assertThat(deserialized.getName(), equalTo(trait.getName()));
        assertThat(deserialized.getSqlType(), equalTo(trait.getSqlType()));
    }
}
