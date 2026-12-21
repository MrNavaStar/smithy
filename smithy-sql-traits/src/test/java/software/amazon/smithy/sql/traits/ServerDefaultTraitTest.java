/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql.traits;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.is;

import org.junit.jupiter.api.Test;
import software.amazon.smithy.model.node.Node;
import software.amazon.smithy.model.shapes.ShapeId;
import software.amazon.smithy.model.traits.TraitFactory;

public class ServerDefaultTraitTest {

    private static final ShapeId TARGET = ShapeId.from("com.example#Thing$id");

    @Test
    public void loadsLiteralValue() {
        TraitFactory factory = TraitFactory.createServiceFactory();
        ServerDefaultTrait trait = (ServerDefaultTrait) factory.createTrait(ServerDefaultTrait.ID,
                TARGET,
                Node.parse("{\"value\": \"pending\"}")).get();

        assertThat(trait.getValue(), equalTo("pending"));
        assertThat(trait.isComputed(), is(false));
    }

    @Test
    public void recognizesComputedValues() {
        TraitFactory factory = TraitFactory.createServiceFactory();

        ServerDefaultTrait uuid = (ServerDefaultTrait) factory.createTrait(ServerDefaultTrait.ID,
                TARGET,
                Node.parse("{\"value\": \"uuid4\"}")).get();
        assertThat(uuid.isComputed(), is(true));

        ServerDefaultTrait now = (ServerDefaultTrait) factory.createTrait(ServerDefaultTrait.ID,
                TARGET,
                Node.parse("{\"value\": \"now\"}")).get();
        assertThat(now.isComputed(), is(true));
    }

    @Test
    public void roundTripsThroughNode() {
        ServerDefaultTrait trait = ServerDefaultTrait.builder().value("now").build();
        ServerDefaultTrait deserialized = (ServerDefaultTrait) ServerDefaultTrait.builder()
                .fromNode(trait.toNode())
                .build();

        assertThat(deserialized.getValue(), equalTo("now"));
        assertThat(deserialized.isComputed(), is(true));
    }
}
