/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql.traits;

import software.amazon.smithy.model.SourceException;
import software.amazon.smithy.model.node.Node;
import software.amazon.smithy.model.node.ObjectNode;
import software.amazon.smithy.model.shapes.ShapeId;
import software.amazon.smithy.model.traits.AbstractTrait;
import software.amazon.smithy.model.traits.AbstractTraitBuilder;
import software.amazon.smithy.model.traits.Trait;
import software.amazon.smithy.utils.SmithyBuilder;
import software.amazon.smithy.utils.ToSmithyBuilder;

/**
 * Marks an operation as mechanically pluggable CRUD against a tabled shape.
 * The trait is a model-level claim about an operation's semantics: it is
 * validated at model-load time, independently of any code generator.
 */
public final class CrudTrait extends AbstractTrait implements ToSmithyBuilder<CrudTrait> {
    public static final ShapeId ID = ShapeId.from("smithy.sql#crud");

    private static final String NAME = "name";
    private static final String MODE = "mode";

    private final String name;
    private final CrudMode mode;

    private CrudTrait(Builder builder) {
        super(ID, builder.getSourceLocation());
        this.name = SmithyBuilder.requiredState(NAME, builder.name);
        if (name.trim().isEmpty()) {
            throw new SourceException("Invalid smithy.sql#crud trait: the table name must not be empty",
                    getSourceLocation());
        }
        this.mode = SmithyBuilder.requiredState(MODE, builder.mode);
    }

    /**
     * @return Returns a builder used to create {@link CrudTrait}.
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * @return Returns the name of the CRUDed table.
     */
    public String getName() {
        return name;
    }

    /**
     * @return Returns the CRUD mode of the operation.
     */
    public CrudMode getMode() {
        return mode;
    }

    @Override
    protected Node createNode() {
        return Node.objectNodeBuilder()
                .sourceLocation(getSourceLocation())
                .withMember(NAME, name)
                .withMember(MODE, mode.getValue())
                .build();
    }

    @Override
    public Builder toBuilder() {
        return builder()
                .name(name)
                .mode(mode);
    }

    /**
     * Builder for creating a {@code CrudTrait}.
     */
    public static final class Builder extends AbstractTraitBuilder<CrudTrait, Builder> {
        private String name;
        private CrudMode mode;

        private Builder() {}

        @Override
        public CrudTrait build() {
            return new CrudTrait(this);
        }

        public Builder name(String name) {
            this.name = name;
            return this;
        }

        public Builder mode(CrudMode mode) {
            this.mode = mode;
            return this;
        }

        public Builder fromNode(Node node) {
            sourceLocation(node);
            ObjectNode objectNode = node.expectObjectNode();
            name(objectNode.expectStringMember(NAME).getValue());
            mode(CrudMode.fromValue(objectNode.expectStringMember(MODE).getValue()));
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
            CrudTrait result = builder().fromNode(value).build();
            result.setNodeCache(value);
            return result;
        }
    }
}
