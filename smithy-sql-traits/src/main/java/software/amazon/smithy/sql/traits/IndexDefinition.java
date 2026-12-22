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
import software.amazon.smithy.model.SourceLocation;
import software.amazon.smithy.model.node.Node;
import software.amazon.smithy.model.node.ObjectNode;
import software.amazon.smithy.utils.SmithyBuilder;

/**
 * One index declaration within the {@code indexes} member of a
 * {@code smithy.sql#table} trait value. This is the Java representation of the
 * private {@code smithy.sql#IndexEntry} shape; it is not a trait itself.
 */
public final class IndexDefinition {
    private final Optional<String> name;
    private final List<String> columns;
    private final boolean unique;

    private IndexDefinition(Builder builder) {
        this.name = Optional.ofNullable(builder.name);
        this.columns = Collections.unmodifiableList(SmithyBuilder.requiredState("columns", builder.columns));
        if (columns.isEmpty()) {
            throw new SourceException("Invalid smithy.sql#table trait: an index entry must name at least one "
                    + "member in its columns", SourceLocation.NONE);
        }
        this.unique = builder.unique;
    }

    /**
     * @return Returns a builder used to create {@link IndexDefinition}.
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * @return Returns the index name override, if set.
     */
    public Optional<String> getName() {
        return name;
    }

    /**
     * @return Returns the names of the members that form the index, in order.
     */
    public List<String> getColumns() {
        return columns;
    }

    /**
     * @return Returns whether the index enforces uniqueness.
     */
    public boolean isUnique() {
        return unique;
    }

    /**
     * Creates an {@link IndexDefinition} from its node value.
     *
     * @param value The object node form of an index entry.
     * @return Returns the created index definition.
     */
    public static IndexDefinition fromNode(Node value) {
        ObjectNode objectNode = value.expectObjectNode();
        Builder builder = builder();
        objectNode.getStringMember("name", builder::name);
        objectNode.getArrayMember("columns")
                .ifPresent(array -> builder.columns(
                        array.getElements()
                                .stream()
                                .map(element -> element.expectStringNode().getValue())
                                .collect(Collectors.toList())));
        builder.unique(objectNode.getBooleanMemberOrDefault("unique"));
        return builder.build();
    }

    /**
     * Builder for creating an {@link IndexDefinition}.
     */
    public static final class Builder implements SmithyBuilder<IndexDefinition> {
        private String name;
        private List<String> columns;
        private boolean unique;

        private Builder() {}

        @Override
        public IndexDefinition build() {
            return new IndexDefinition(this);
        }

        public Builder name(String name) {
            this.name = name;
            return this;
        }

        public Builder columns(List<String> columns) {
            this.columns = columns;
            return this;
        }

        public Builder unique(boolean unique) {
            this.unique = unique;
            return this;
        }
    }
}
