/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import software.amazon.smithy.model.node.Node;
import software.amazon.smithy.model.node.ToNode;

/**
 * A secondary index declared on a {@link SqlTable}.
 */
public final class SqlIndex implements ToNode {
    private final String name;
    private final List<String> columns;
    private final boolean unique;

    SqlIndex(String name, List<String> columns, boolean unique) {
        this.name = Objects.requireNonNull(name);
        this.columns = Collections.unmodifiableList(Objects.requireNonNull(columns));
        this.unique = unique;
    }

    /**
     * @return Returns the name of the index.
     */
    public String getName() {
        return name;
    }

    /**
     * @return Returns the names of the indexed columns, in order.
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

    @Override
    public Node toNode() {
        return Node.objectNodeBuilder()
                .withMember("name", name)
                .withMember("columns", Node.fromStrings(columns))
                .withMember("unique", unique)
                .build();
    }
}
