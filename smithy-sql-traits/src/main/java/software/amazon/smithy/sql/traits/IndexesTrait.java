/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql.traits;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import software.amazon.smithy.model.SourceException;
import software.amazon.smithy.model.node.ArrayNode;
import software.amazon.smithy.model.node.Node;
import software.amazon.smithy.model.node.ObjectNode;
import software.amazon.smithy.model.shapes.ShapeId;
import software.amazon.smithy.model.traits.AbstractTrait;
import software.amazon.smithy.model.traits.AbstractTraitBuilder;
import software.amazon.smithy.model.traits.Trait;
import software.amazon.smithy.utils.SmithyBuilder;
import software.amazon.smithy.utils.ToSmithyBuilder;

/**
 * Declares secondary indexes on a {@code smithy.sql#table} shape.
 */
public final class IndexesTrait extends AbstractTrait implements ToSmithyBuilder<IndexesTrait> {
    public static final ShapeId ID = ShapeId.from("smithy.sql#indexes");

    private static final String ENTRIES = "entries";

    private final List<IndexDefinition> entries;

    private IndexesTrait(Builder builder) {
        super(ID, builder.getSourceLocation());
        this.entries = Collections.unmodifiableList(SmithyBuilder.requiredState(ENTRIES, builder.entries));
        if (entries.isEmpty()) {
            throw new SourceException("Invalid smithy.sql#indexes trait: entries must not be empty",
                    getSourceLocation());
        }
    }

    /**
     * @return Returns a builder used to create {@link IndexesTrait}.
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * @return Returns the index entries, in declaration order.
     */
    public List<IndexDefinition> getEntries() {
        return entries;
    }

    @Override
    protected Node createNode() {
        return Node.objectNodeBuilder()
                .sourceLocation(getSourceLocation())
                .withMember(ENTRIES,
                        Node.fromNodes(entries.stream()
                                .map(entry -> {
                                    ObjectNode.Builder entryBuilder = Node.objectNodeBuilder()
                                            .withMember("columns", Node.fromStrings(entry.getColumns()))
                                            .withMember("unique", entry.isUnique());
                                    entry.getName().ifPresent(name -> entryBuilder.withMember("name", name));
                                    return entryBuilder.build();
                                })
                                .collect(Collectors.toList())))
                .build();
    }

    @Override
    public Builder toBuilder() {
        return builder().entries(entries);
    }

    /**
     * Builder for creating an {@code IndexesTrait}.
     */
    public static final class Builder extends AbstractTraitBuilder<IndexesTrait, Builder> {
        private List<IndexDefinition> entries;

        private Builder() {}

        @Override
        public IndexesTrait build() {
            return new IndexesTrait(this);
        }

        public Builder entries(List<IndexDefinition> entries) {
            this.entries = entries;
            return this;
        }

        public Builder fromNode(Node node) {
            sourceLocation(node);
            ObjectNode objectNode = node.expectObjectNode();
            ArrayNode entriesNode = objectNode.expectArrayMember(ENTRIES);
            entries(entriesNode.getElements()
                    .stream()
                    .map(IndexDefinition::fromNode)
                    .collect(Collectors.toList()));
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
            IndexesTrait result = builder().fromNode(value).build();
            result.setNodeCache(value);
            return result;
        }
    }
}
