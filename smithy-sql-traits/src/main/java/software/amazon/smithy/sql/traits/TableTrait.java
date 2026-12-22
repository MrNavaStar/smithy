/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql.traits;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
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
 * Marks a structure shape as a persisted entity and names the SQL table that
 * stores it.
 *
 * @see <a href="https://github.com/smithy-lang/smithy/blob/main/designs/spec-driven-sql.md">Spec-driven
 *      SQL design</a>
 */
public final class TableTrait extends AbstractTrait implements ToSmithyBuilder<TableTrait> {
    public static final ShapeId ID = ShapeId.from("smithy.sql#table");

    private static final String NAME = "name";
    private static final String SCHEMA = "schema";
    private static final String PRIMARY_KEYS = "primaryKeys";
    private static final String INDEXES = "indexes";

    private final String name;
    private final Optional<String> schema;
    private final List<String> primaryKeys;
    private final List<IndexDefinition> indexes;

    private TableTrait(Builder builder) {
        super(ID, builder.getSourceLocation());
        this.name = SmithyBuilder.requiredState(NAME, builder.name);
        if (name.trim().isEmpty()) {
            throw new SourceException("Invalid smithy.sql#table trait: the table name must not be empty",
                    getSourceLocation());
        }
        this.schema = Optional.ofNullable(builder.schema);
        if (builder.schema != null && builder.schema.trim().isEmpty()) {
            throw new SourceException("Invalid smithy.sql#table trait: the schema qualifier must not be empty",
                    getSourceLocation());
        }
        if (builder.primaryKeys != null && builder.primaryKeys.isEmpty()) {
            throw new SourceException(
                    "Invalid smithy.sql#table trait: primaryKeys must name at least one member",
                    getSourceLocation());
        }
        if (builder.indexes != null && builder.indexes.isEmpty()) {
            throw new SourceException(
                    "Invalid smithy.sql#table trait: indexes must declare at least one index entry",
                    getSourceLocation());
        }
        this.primaryKeys = builder.primaryKeys == null
                ? Collections.singletonList("id")
                : Collections.unmodifiableList(builder.primaryKeys);
        this.indexes = builder.indexes == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(builder.indexes);
    }

    /**
     * @return Returns a builder used to create {@link TableTrait}.
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * @return Returns the name of the SQL table.
     */
    public String getName() {
        return name;
    }

    /**
     * @return Returns the optional schema qualifier of the table.
     */
    public Optional<String> getSchema() {
        return schema;
    }

    /**
     * @return Returns the names of the members that form the primary key.
     *     Defaults to a single member named {@code id}.
     */
    public List<String> getPrimaryKeys() {
        return primaryKeys;
    }

    /**
     * @return Returns the secondary index declarations, in declaration order.
     *     Empty when the trait does not declare any indexes.
     */
    public List<IndexDefinition> getIndexes() {
        return indexes;
    }

    @Override
    protected Node createNode() {
        ObjectNode.Builder builder = Node.objectNodeBuilder()
                .sourceLocation(getSourceLocation())
                .withMember(NAME, name);
        schema.ifPresent(value -> builder.withMember(SCHEMA, value));
        builder.withMember(PRIMARY_KEYS, Node.fromStrings(primaryKeys));
        if (!indexes.isEmpty()) {
            builder.withMember(INDEXES,
                    Node.fromNodes(indexes.stream()
                            .map(entry -> {
                                ObjectNode.Builder entryBuilder = Node.objectNodeBuilder()
                                        .withMember("columns", Node.fromStrings(entry.getColumns()))
                                        .withMember("unique", entry.isUnique());
                                entry.getName().ifPresent(indexName -> entryBuilder.withMember("name", indexName));
                                return entryBuilder.build();
                            })
                            .collect(Collectors.toList())));
        }
        return builder.build();
    }

    @Override
    public Builder toBuilder() {
        return builder()
                .name(name)
                .schema(schema.orElse(null))
                .primaryKeys(primaryKeys)
                .indexes(indexes);
    }

    /**
     * Builder for creating a {@code TableTrait}.
     */
    public static final class Builder extends AbstractTraitBuilder<TableTrait, Builder> {
        private String name;
        private String schema;
        private List<String> primaryKeys;
        private List<IndexDefinition> indexes;

        private Builder() {}

        @Override
        public TableTrait build() {
            return new TableTrait(this);
        }

        public Builder name(String name) {
            this.name = name;
            return this;
        }

        public Builder schema(String schema) {
            this.schema = schema;
            return this;
        }

        public Builder primaryKeys(List<String> primaryKeys) {
            this.primaryKeys = primaryKeys;
            return this;
        }

        public Builder indexes(List<IndexDefinition> indexes) {
            this.indexes = indexes;
            return this;
        }

        public Builder fromNode(Node node) {
            sourceLocation(node);
            ObjectNode objectNode = node.expectObjectNode();
            name(objectNode.expectStringMember(NAME).getValue());
            objectNode.getStringMember(SCHEMA, this::schema);
            objectNode.getArrayMember(PRIMARY_KEYS)
                    .ifPresent(array -> primaryKeys(
                            array.getElements()
                                    .stream()
                                    .map(element -> element.expectStringNode().getValue())
                                    .collect(Collectors.toList())));
            objectNode.getArrayMember(INDEXES)
                    .ifPresent(array -> indexes(
                            array.getElements()
                                    .stream()
                                    .map(IndexDefinition::fromNode)
                                    .collect(Collectors.toList())));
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
            TableTrait result = builder().fromNode(value).build();
            result.setNodeCache(value);
            return result;
        }
    }
}
