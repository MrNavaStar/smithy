/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql.traits;

import software.amazon.smithy.model.node.Node;
import software.amazon.smithy.model.node.ObjectNode;
import software.amazon.smithy.model.shapes.ShapeId;
import software.amazon.smithy.model.traits.AbstractTrait;
import software.amazon.smithy.model.traits.AbstractTraitBuilder;
import software.amazon.smithy.model.traits.Trait;
import software.amazon.smithy.utils.SmithyBuilder;
import software.amazon.smithy.utils.ToSmithyBuilder;

/**
 * Applies a server-side default to a member of a {@code smithy.sql#table}
 * shape: when a client omits the member, the server fills it in before
 * persisting.
 *
 * <p>The value is either one of the reserved computed values {@code uuid4}
 * and {@code now}, or a literal that is validated against the member's target
 * shape at model-load time.
 */
public final class ServerDefaultTrait extends AbstractTrait implements ToSmithyBuilder<ServerDefaultTrait> {
    public static final ShapeId ID = ShapeId.from("smithy.sql#serverDefault");

    /** Reserved value: generate a random UUID. */
    public static final String UUID4 = "uuid4";

    /** Reserved value: fill in the current timestamp. */
    public static final String NOW = "now";

    private static final String VALUE = "value";

    private final String value;

    private ServerDefaultTrait(Builder builder) {
        super(ID, builder.getSourceLocation());
        this.value = SmithyBuilder.requiredState(VALUE, builder.value);
    }

    /**
     * @return Returns a builder used to create {@link ServerDefaultTrait}.
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * @return Returns the default value: {@code uuid4}, {@code now}, or a literal.
     */
    public String getValue() {
        return value;
    }

    /**
     * @return Returns whether the value is a computed default rather than a literal.
     */
    public boolean isComputed() {
        return UUID4.equals(value) || NOW.equals(value);
    }

    @Override
    protected Node createNode() {
        return Node.objectNodeBuilder()
                .sourceLocation(getSourceLocation())
                .withMember(VALUE, value)
                .build();
    }

    @Override
    public Builder toBuilder() {
        return builder().value(value);
    }

    /**
     * Builder for creating a {@code ServerDefaultTrait}.
     */
    public static final class Builder extends AbstractTraitBuilder<ServerDefaultTrait, Builder> {
        private String value;

        private Builder() {}

        @Override
        public ServerDefaultTrait build() {
            return new ServerDefaultTrait(this);
        }

        public Builder value(String value) {
            this.value = value;
            return this;
        }

        public Builder fromNode(Node node) {
            sourceLocation(node);
            ObjectNode objectNode = node.expectObjectNode();
            value(objectNode.expectStringMember(VALUE).getValue());
            return this;
        }
    }

    /**
     * Implements {@link AbstractTrait.Provider}.
     */
    public static final class Provider extends AbstractTrait.Provider {
        public Provider() {
            super(ID);
        }

        @Override
        public Trait createTrait(ShapeId target, Node value) {
            ServerDefaultTrait result = builder().fromNode(value).build();
            result.setNodeCache(value);
            return result;
        }
    }
}
