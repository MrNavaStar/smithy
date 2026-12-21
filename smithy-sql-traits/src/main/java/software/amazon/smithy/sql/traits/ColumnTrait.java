/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql.traits;

import java.util.Optional;
import software.amazon.smithy.model.SourceException;
import software.amazon.smithy.model.node.Node;
import software.amazon.smithy.model.node.ObjectNode;
import software.amazon.smithy.model.shapes.ShapeId;
import software.amazon.smithy.model.traits.AbstractTrait;
import software.amazon.smithy.model.traits.AbstractTraitBuilder;
import software.amazon.smithy.model.traits.Trait;
import software.amazon.smithy.utils.ToSmithyBuilder;

/**
 * Overrides how a member of a {@code smithy.sql#table} shape maps to a column.
 */
public final class ColumnTrait extends AbstractTrait implements ToSmithyBuilder<ColumnTrait> {
    public static final ShapeId ID = ShapeId.from("smithy.sql#column");

    private static final String NAME = "name";
    private static final String SQL_TYPE = "sqlType";

    private final Optional<String> name;
    private final Optional<String> sqlType;

    private ColumnTrait(Builder builder) {
        super(ID, builder.getSourceLocation());
        this.name = Optional.ofNullable(builder.name);
        this.sqlType = Optional.ofNullable(builder.sqlType);
        if (name.isPresent() && name.get().trim().isEmpty()) {
            throw new SourceException("Invalid smithy.sql#column trait: the column name must not be empty",
                    getSourceLocation());
        }
        if (sqlType.isPresent() && sqlType.get().trim().isEmpty()) {
            throw new SourceException("Invalid smithy.sql#column trait: the SQL type must not be empty",
                    getSourceLocation());
        }
    }

    /**
     * @return Returns a builder used to create {@link ColumnTrait}.
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * @return Returns the column name override, if set.
     */
    public Optional<String> getName() {
        return name;
    }

    /**
     * @return Returns the SQL type override, if set.
     */
    public Optional<String> getSqlType() {
        return sqlType;
    }

    @Override
    protected Node createNode() {
        ObjectNode.Builder builder = Node.objectNodeBuilder().sourceLocation(getSourceLocation());
        name.ifPresent(value -> builder.withMember(NAME, value));
        sqlType.ifPresent(value -> builder.withMember(SQL_TYPE, value));
        return builder.build();
    }

    @Override
    public Builder toBuilder() {
        return builder()
                .name(name.orElse(null))
                .sqlType(sqlType.orElse(null));
    }

    /**
     * Builder for creating a {@code ColumnTrait}.
     */
    public static final class Builder extends AbstractTraitBuilder<ColumnTrait, Builder> {
        private String name;
        private String sqlType;

        private Builder() {}

        @Override
        public ColumnTrait build() {
            return new ColumnTrait(this);
        }

        public Builder name(String name) {
            this.name = name;
            return this;
        }

        public Builder sqlType(String sqlType) {
            this.sqlType = sqlType;
            return this;
        }

        public Builder fromNode(Node node) {
            sourceLocation(node);
            ObjectNode objectNode = node.expectObjectNode();
            objectNode.getStringMember(NAME, this::name);
            objectNode.getStringMember(SQL_TYPE, this::sqlType);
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
            ColumnTrait result = builder().fromNode(value).build();
            result.setNodeCache(value);
            return result;
        }
    }
}
