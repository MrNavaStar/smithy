/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql;

import java.util.Objects;
import software.amazon.smithy.model.node.Node;
import software.amazon.smithy.model.node.ToNode;
import software.amazon.smithy.sql.traits.OnDelete;

/**
 * A foreign key from a column of a {@link SqlTable} to a column of another
 * table.
 */
public final class SqlForeignKey implements ToNode {
    private final String column;
    private final String table;
    private final String referencedColumn;
    private final OnDelete onDelete;

    SqlForeignKey(String column, String table, String referencedColumn, OnDelete onDelete) {
        this.column = Objects.requireNonNull(column);
        this.table = Objects.requireNonNull(table);
        this.referencedColumn = Objects.requireNonNull(referencedColumn);
        this.onDelete = Objects.requireNonNull(onDelete);
    }

    /**
     * @return Returns the name of the referencing column in the owning table.
     */
    public String getColumn() {
        return column;
    }

    /**
     * @return Returns the name of the referenced table.
     */
    public String getTable() {
        return table;
    }

    /**
     * @return Returns the name of the referenced column in the referenced
     *     table.
     */
    public String getReferencedColumn() {
        return referencedColumn;
    }

    /**
     * @return Returns the {@code ON DELETE} behavior of the foreign key.
     */
    public OnDelete getOnDelete() {
        return onDelete;
    }

    @Override
    public Node toNode() {
        return Node.objectNodeBuilder()
                .withMember("column", column)
                .withMember("table", table)
                .withMember("referencedColumn", referencedColumn)
                .withMember("onDelete", onDelete.getValue())
                .build();
    }
}
