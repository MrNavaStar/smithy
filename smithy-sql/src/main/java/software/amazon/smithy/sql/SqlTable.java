/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import software.amazon.smithy.model.node.Node;
import software.amazon.smithy.model.node.ObjectNode;
import software.amazon.smithy.model.node.ToNode;
import software.amazon.smithy.model.shapes.ShapeId;

/**
 * A SQL table projected from a Smithy structure shape annotated with
 * {@code @smithy.sql#table}.
 */
public final class SqlTable implements ToNode {
    private final ShapeId shapeId;
    private final String name;
    private final Optional<String> schema;
    private final List<String> primaryKeys;
    private final List<SqlColumn> columns;
    private final List<SqlForeignKey> foreignKeys;
    private final List<SqlIndex> indexes;

    SqlTable(Builder builder) {
        this.shapeId = Objects.requireNonNull(builder.shapeId);
        this.name = Objects.requireNonNull(builder.name);
        this.schema = Optional.ofNullable(builder.schema);
        this.primaryKeys = Collections.unmodifiableList(Objects.requireNonNull(builder.primaryKeys));
        this.columns = Collections.unmodifiableList(Objects.requireNonNull(builder.columns));
        this.foreignKeys = Collections.unmodifiableList(Objects.requireNonNull(builder.foreignKeys));
        this.indexes = Collections.unmodifiableList(Objects.requireNonNull(builder.indexes));
    }

    /**
     * @return Returns a builder used to create {@link SqlTable}.
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * @return Returns the ID of the Smithy shape this table was projected
     *     from.
     */
    public ShapeId getShapeId() {
        return shapeId;
    }

    /**
     * @return Returns the name of the table.
     */
    public String getName() {
        return name;
    }

    /**
     * @return Returns the schema qualifier of the table, if set.
     */
    public Optional<String> getSchema() {
        return schema;
    }

    /**
     * @return Returns the names of the primary key columns, in order.
     */
    public List<String> getPrimaryKeys() {
        return primaryKeys;
    }

    /**
     * @return Returns the columns of the table, in projection order.
     */
    public List<SqlColumn> getColumns() {
        return columns;
    }

    /**
     * @return Returns the foreign keys declared on the table.
     */
    public List<SqlForeignKey> getForeignKeys() {
        return foreignKeys;
    }

    /**
     * @return Returns the secondary indexes declared on the table.
     */
    public List<SqlIndex> getIndexes() {
        return indexes;
    }

    @Override
    public Node toNode() {
        ObjectNode.Builder builder = Node.objectNodeBuilder()
                .withMember("name", name)
                .withMember("shape", shapeId.toString())
                .withMember("primaryKeys", Node.fromStrings(primaryKeys));
        schema.ifPresent(value -> builder.withMember("schema", value));
        builder.withMember("columns",
                Node.fromNodes(columns.stream()
                        .map(SqlColumn::toNode)
                        .collect(Collectors.toList())));
        if (!foreignKeys.isEmpty()) {
            builder.withMember("foreignKeys",
                    Node.fromNodes(foreignKeys.stream()
                            .map(SqlForeignKey::toNode)
                            .collect(Collectors.toList())));
        }
        if (!indexes.isEmpty()) {
            builder.withMember("indexes",
                    Node.fromNodes(indexes.stream()
                            .map(SqlIndex::toNode)
                            .collect(Collectors.toList())));
        }
        return builder.build();
    }

    /**
     * Builder for creating a {@code SqlTable}.
     */
    public static final class Builder implements software.amazon.smithy.utils.SmithyBuilder<SqlTable> {
        private ShapeId shapeId;
        private String name;
        private String schema;
        private List<String> primaryKeys = Collections.emptyList();
        private List<SqlColumn> columns = Collections.emptyList();
        private List<SqlForeignKey> foreignKeys = Collections.emptyList();
        private List<SqlIndex> indexes = Collections.emptyList();

        private Builder() {}

        @Override
        public SqlTable build() {
            return new SqlTable(this);
        }

        public Builder shapeId(ShapeId shapeId) {
            this.shapeId = shapeId;
            return this;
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

        public Builder columns(List<SqlColumn> columns) {
            this.columns = columns;
            return this;
        }

        public Builder foreignKeys(List<SqlForeignKey> foreignKeys) {
            this.foreignKeys = foreignKeys;
            return this;
        }

        public Builder indexes(List<SqlIndex> indexes) {
            this.indexes = indexes;
            return this;
        }
    }
}
