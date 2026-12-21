/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql.traits;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.is;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import software.amazon.smithy.model.node.Node;
import software.amazon.smithy.model.shapes.ShapeId;
import software.amazon.smithy.model.traits.Trait;
import software.amazon.smithy.model.traits.TraitFactory;

public class MoneyTraitTest {

    private static final ShapeId TARGET = ShapeId.from("com.example#Price");

    @Test
    public void loadsMarkerTrait() {
        TraitFactory factory = TraitFactory.createServiceFactory();
        Optional<Trait> trait = factory.createTrait(MoneyTrait.ID, TARGET, Node.parse("{}"));

        assertThat(trait.isPresent(), is(true));
        assertThat(trait.get().toNode(), equalTo(Node.objectNode()));
    }

    @Test
    public void hasNoArgConstructor() {
        assertThat(new MoneyTrait().toNode(), equalTo(Node.objectNode()));
    }
}
