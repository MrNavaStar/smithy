/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql.traits;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.instanceOf;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Arrays;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import software.amazon.smithy.model.SourceException;
import software.amazon.smithy.model.node.Node;
import software.amazon.smithy.model.shapes.ShapeId;
import software.amazon.smithy.model.traits.Trait;
import software.amazon.smithy.model.traits.TraitFactory;

public class TableTraitTest {

    private static final ShapeId TARGET = ShapeId.from("com.example#Thing");

    @Test
    public void loadsMinimalTrait() {
        TraitFactory factory = TraitFactory.createServiceFactory();
        Optional<Trait> trait = factory.createTrait(TableTrait.ID, TARGET, Node.parse("{\"name\": \"things\"}"));

        assertThat(trait.isPresent(), is(true));
        assertThat(trait.get(), instanceOf(TableTrait.class));
        TableTrait tableTrait = (TableTrait) trait.get();
        assertThat(tableTrait.getName(), equalTo("things"));
        assertThat(tableTrait.getSchema().isPresent(), is(false));
        assertThat(tableTrait.getPrimaryKeys(), contains("id"));
        assertThat(tableTrait.getIndexes().isEmpty(), is(true));
    }

    @Test
    public void loadsAllMembers() {
        TraitFactory factory = TraitFactory.createServiceFactory();
        Node node = Node.parse("{\"name\": \"things\", \"schema\": \"app\", \"primaryKeys\": [\"id\", \"version\"]}");
        TableTrait tableTrait = (TableTrait) factory.createTrait(TableTrait.ID, TARGET, node).get();

        assertThat(tableTrait.getName(), equalTo("things"));
        assertThat(tableTrait.getSchema().get(), equalTo("app"));
        assertThat(tableTrait.getPrimaryKeys(), contains("id", "version"));
    }

    @Test
    public void loadsIndexes() {
        TraitFactory factory = TraitFactory.createServiceFactory();
        Node node = Node.parse("{\"name\": \"things\", \"indexes\": ["
                + "{\"columns\": [\"email\"], \"unique\": true},"
                + "{\"name\": \"things_name_idx\", \"columns\": [\"name\"]}"
                + "]}");
        TableTrait tableTrait = (TableTrait) factory.createTrait(TableTrait.ID, TARGET, node).get();

        assertThat(tableTrait.getIndexes().size(), equalTo(2));

        IndexDefinition first = tableTrait.getIndexes().get(0);
        assertThat(first.getName().isPresent(), is(false));
        assertThat(first.getColumns(), contains("email"));
        assertThat(first.isUnique(), is(true));

        IndexDefinition second = tableTrait.getIndexes().get(1);
        assertThat(second.getName().get(), equalTo("things_name_idx"));
        assertThat(second.getColumns(), contains("name"));
        assertThat(second.isUnique(), is(false));
    }

    @Test
    public void rejectsEmptyEntries() {
        TraitFactory factory = TraitFactory.createServiceFactory();
        assertThrows(SourceException.class,
                () -> factory
                        .createTrait(TableTrait.ID, TARGET, Node.parse("{\"name\": \"things\", \"indexes\": []}")));
    }

    @Test
    public void rejectsEntryWithoutColumns() {
        TraitFactory factory = TraitFactory.createServiceFactory();
        assertThrows(RuntimeException.class,
                () -> factory.createTrait(TableTrait.ID,
                        TARGET,
                        Node.parse("{\"name\": \"things\", \"indexes\": [{\"unique\": true}]}")));
    }

    @Test
    public void rejectsEmptyName() {
        TraitFactory factory = TraitFactory.createServiceFactory();
        assertThrows(SourceException.class,
                () -> factory.createTrait(TableTrait.ID, TARGET, Node.parse("{\"name\": \"  \"}")));
    }

    @Test
    public void rejectsEmptyPrimaryKeyList() {
        TraitFactory factory = TraitFactory.createServiceFactory();
        assertThrows(SourceException.class,
                () -> factory
                        .createTrait(TableTrait.ID, TARGET, Node.parse("{\"name\": \"things\", \"primaryKeys\": []}")));
    }

    @Test
    public void roundTripsThroughNode() {
        TableTrait trait = TableTrait.builder()
                .name("things")
                .schema("app")
                .primaryKeys(Arrays.asList("id", "version"))
                .indexes(Arrays.asList(IndexDefinition.builder()
                        .name("email_idx")
                        .columns(Arrays.asList("email"))
                        .unique(true)
                        .build()))
                .build();

        Node node = trait.toNode();
        TableTrait deserialized = (TableTrait) TableTrait.builder().fromNode(node).build();
        assertThat(deserialized.getName(), equalTo(trait.getName()));
        assertThat(deserialized.getSchema(), equalTo(trait.getSchema()));
        assertThat(deserialized.getPrimaryKeys(), equalTo(trait.getPrimaryKeys()));
        assertThat(deserialized.getIndexes().size(), equalTo(1));
        assertThat(deserialized.getIndexes().get(0).getName().get(), equalTo("email_idx"));
        assertThat(deserialized.getIndexes().get(0).getColumns(), contains("email"));
        assertThat(deserialized.getIndexes().get(0).isUnique(), is(true));
    }

    @Test
    public void builderRequiresName() {
        assertThrows(IllegalStateException.class, () -> TableTrait.builder().build());
    }
}
