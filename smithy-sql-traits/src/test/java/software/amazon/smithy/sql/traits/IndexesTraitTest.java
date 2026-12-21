/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql.traits;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import software.amazon.smithy.model.SourceException;
import software.amazon.smithy.model.node.Node;
import software.amazon.smithy.model.shapes.ShapeId;
import software.amazon.smithy.model.traits.TraitFactory;

public class IndexesTraitTest {

    private static final ShapeId TARGET = ShapeId.from("com.example#Thing");

    @Test
    public void loadsEntries() {
        TraitFactory factory = TraitFactory.createServiceFactory();
        Node node = Node.parse("{\"entries\": ["
                + "{\"columns\": [\"email\"], \"unique\": true},"
                + "{\"name\": \"customer_name_idx\", \"columns\": [\"customer\", \"name\"]}"
                + "]}");
        IndexesTrait indexesTrait = (IndexesTrait) factory.createTrait(IndexesTrait.ID, TARGET, node).get();

        assertThat(indexesTrait.getEntries().size(), equalTo(2));

        IndexDefinition first = indexesTrait.getEntries().get(0);
        assertThat(first.getName().isPresent(), is(false));
        assertThat(first.getColumns(), contains("email"));
        assertThat(first.isUnique(), is(true));

        IndexDefinition second = indexesTrait.getEntries().get(1);
        assertThat(second.getName().get(), equalTo("customer_name_idx"));
        assertThat(second.getColumns(), contains("customer", "name"));
        assertThat(second.isUnique(), is(false));
    }

    @Test
    public void rejectsEmptyEntries() {
        TraitFactory factory = TraitFactory.createServiceFactory();
        assertThrows(SourceException.class,
                () -> factory.createTrait(IndexesTrait.ID, TARGET, Node.parse("{\"entries\": []}")));
    }

    @Test
    public void rejectsEntryWithoutColumns() {
        TraitFactory factory = TraitFactory.createServiceFactory();
        assertThrows(RuntimeException.class,
                () -> factory.createTrait(IndexesTrait.ID, TARGET, Node.parse("{\"entries\": [{\"unique\": true}]}")));
    }

    @Test
    public void rejectsMissingEntries() {
        TraitFactory factory = TraitFactory.createServiceFactory();
        assertThrows(RuntimeException.class, () -> factory.createTrait(IndexesTrait.ID, TARGET, Node.parse("{}")));
    }

    @Test
    public void roundTripsThroughNode() {
        IndexesTrait trait = IndexesTrait.builder()
                .entries(java.util.Collections.singletonList(IndexDefinition.builder()
                        .name("email_idx")
                        .columns(java.util.Collections.singletonList("email"))
                        .unique(true)
                        .build()))
                .build();
        IndexesTrait deserialized = (IndexesTrait) IndexesTrait.builder().fromNode(trait.toNode()).build();

        assertThat(deserialized.getEntries().size(), equalTo(1));
        assertThat(deserialized.getEntries().get(0).getName().get(), equalTo("email_idx"));
        assertThat(deserialized.getEntries().get(0).getColumns(), contains("email"));
        assertThat(deserialized.getEntries().get(0).isUnique(), is(true));
    }
}
