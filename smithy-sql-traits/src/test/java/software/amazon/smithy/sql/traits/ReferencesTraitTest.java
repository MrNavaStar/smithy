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

public class ReferencesTraitTest {

    private static final ShapeId TARGET = ShapeId.from("com.example#Thing$member");

    @Test
    public void appliesDefaults() {
        TraitFactory factory = TraitFactory.createServiceFactory();
        Optional<Trait> trait = factory.createTrait(ReferencesTrait.ID, TARGET, Node.parse("{\"table\": \"users\"}"));

        assertThat(trait.isPresent(), is(true));
        ReferencesTrait referencesTrait = (ReferencesTrait) trait.get();
        assertThat(referencesTrait.getTable(), equalTo("users"));
        assertThat(referencesTrait.getColumn(), equalTo("id"));
        assertThat(referencesTrait.getOnDelete(), is(OnDelete.RESTRICT));
    }

    @Test
    public void loadsAllMembers() {
        TraitFactory factory = TraitFactory.createServiceFactory();
        Node node = Node.parse("{\"table\": \"users\", \"column\": \"legacyId\", \"onDelete\": \"cascade\"}");
        ReferencesTrait referencesTrait = (ReferencesTrait) factory.createTrait(ReferencesTrait.ID, TARGET, node).get();

        assertThat(referencesTrait.getTable(), equalTo("users"));
        assertThat(referencesTrait.getColumn(), equalTo("legacyId"));
        assertThat(referencesTrait.getOnDelete(), is(OnDelete.CASCADE));
    }

    @Test
    public void rejectsMissingTable() {
        TraitFactory factory = TraitFactory.createServiceFactory();
        assertThrows(RuntimeException.class,
                () -> factory.createTrait(ReferencesTrait.ID, TARGET, Node.parse("{}")));
    }

    @Test
    public void rejectsUnknownOnDelete() {
        TraitFactory factory = TraitFactory.createServiceFactory();
        assertThrows(SourceException.class,
                () -> factory.createTrait(ReferencesTrait.ID,
                        TARGET,
                        Node.parse("{\"table\": \"users\", \"onDelete\": \"explode\"}")));
    }

    @Test
    public void roundTripsThroughNode() {
        ReferencesTrait trait = ReferencesTrait.builder()
                .table("users")
                .column("legacyId")
                .onDelete(OnDelete.SET_NULL)
                .build();
        ReferencesTrait deserialized = (ReferencesTrait) ReferencesTrait.builder().fromNode(trait.toNode()).build();

        assertThat(deserialized.getTable(), equalTo(trait.getTable()));
        assertThat(deserialized.getColumn(), equalTo(trait.getColumn()));
        assertThat(deserialized.getOnDelete(), equalTo(trait.getOnDelete()));
    }
}
