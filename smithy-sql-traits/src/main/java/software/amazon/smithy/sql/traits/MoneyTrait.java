/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql.traits;

import software.amazon.smithy.model.node.Node;
import software.amazon.smithy.model.node.ObjectNode;
import software.amazon.smithy.model.shapes.ShapeId;
import software.amazon.smithy.model.traits.AnnotationTrait;

/**
 * Marks a structure shape as a monetary value object.
 *
 * <p>The shape opts into the portable monetary mapping regardless of its
 * name: its {@code amount} member must be integral (floats are rejected) and
 * is persisted as integer minor units, and its {@code currency} member must be
 * a string and is persisted as a 3-character ISO 4217 code.
 */
public final class MoneyTrait extends AnnotationTrait {
    public static final ShapeId ID = ShapeId.from("smithy.sql#money");

    public MoneyTrait(ObjectNode node) {
        super(ID, node);
    }

    public MoneyTrait() {
        this(Node.objectNode());
    }

    public static final class Provider extends AnnotationTrait.Provider<MoneyTrait> {
        public Provider() {
            super(ID, MoneyTrait::new);
        }
    }
}
