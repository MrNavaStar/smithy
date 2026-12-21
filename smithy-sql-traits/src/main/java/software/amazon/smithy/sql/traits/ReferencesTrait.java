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
 * Declares a foreign key from a member of a {@code smithy.sql#table} shape to
 * a column of another tabled shape.
 */
public final class ReferencesTrait extends AbstractTrait implements ToSmithyBuilder<ReferencesTrait> {
    public static final ShapeId ID = ShapeId.from("smithy.sql#references");

    private static final String TABLE = "table";
    private static final String COLUMN = "column";
    private static final String ON_DELETE = "onDelete";

    private final String table;
    private final String column;
    private final OnDelete onDelete;

    private ReferencesTrait(Builder builder) {
        super(ID, builder.getSourceLocation());
        this.table = SmithyBuilder.requiredState(TABLE, builder.table);
        if (table.trim().isEmpty()) {
            throw new SourceException("Invalid smithy.sql#references trait: the referenced table name must not be "
                    + "empty", getSourceLocation());
        }
        this.column = builder.column == null ? "id" : builder.column;
        if (column.trim().isEmpty()) {
            throw new SourceException("Invalid smithy.sql#references trait: the referenced member name must not be "
                    + "empty", getSourceLocation());
        }
        this.onDelete = builder.onDelete == null ? OnDelete.RESTRICT : builder.onDelete;
    }

    /**
     * @return Returns a builder used to create {@link ReferencesTrait}.
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * @return Returns the name of the referenced table.
     */
    public String getTable() {
        return table;
    }

    /**
     * @return Returns the name of the referenced member. Defaults to {@code id}.
     */
    public String getColumn() {
        return column;
    }

    /**
     * @return Returns the {@code ON DELETE} behavior. Defaults to {@link OnDelete#RESTRICT}.
     */
    public OnDelete getOnDelete() {
        return onDelete;
    }

    @Override
    protected Node createNode() {
        return Node.objectNodeBuilder()
                .sourceLocation(getSourceLocation())
                .withMember(TABLE, table)
                .withMember(COLUMN, column)
                .withMember(ON_DELETE, onDelete.getValue())
                .build();
    }

    @Override
    public Builder toBuilder() {
        return builder()
                .table(table)
                .column(column)
                .onDelete(onDelete);
    }

    /**
     * Builder for creating a {@code ReferencesTrait}.
     */
    public static final class Builder extends AbstractTraitBuilder<ReferencesTrait, Builder> {
        private String table;
        private String column;
        private OnDelete onDelete;

        private Builder() {}

        @Override
        public ReferencesTrait build() {
            return new ReferencesTrait(this);
        }

        public Builder table(String table) {
            this.table = table;
            return this;
        }

        public Builder column(String column) {
            this.column = column;
            return this;
        }

        public Builder onDelete(OnDelete onDelete) {
            this.onDelete = onDelete;
            return this;
        }

        public Builder fromNode(Node node) {
            sourceLocation(node);
            ObjectNode objectNode = node.expectObjectNode();
            table(objectNode.expectStringMember(TABLE).getValue());
            objectNode.getStringMember(COLUMN, this::column);
            objectNode.getStringMember(ON_DELETE, onDelete -> onDelete(OnDelete.fromValue(onDelete)));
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
            ReferencesTrait result = builder().fromNode(value).build();
            result.setNodeCache(value);
            return result;
        }
    }
}
