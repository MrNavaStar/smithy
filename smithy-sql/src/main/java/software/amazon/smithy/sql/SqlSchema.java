/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import software.amazon.smithy.model.node.Node;
import software.amazon.smithy.model.node.ToNode;

/**
 * The canonical SQL schema projection of a Smithy model: every table
 * declared with {@code @smithy.sql#table} plus every CRUD operation declared
 * with {@code @smithy.sql#crud}.
 *
 * <p>The projection is serialized to {@code sql-schema.json} by the
 * {@code sqlSchema} smithy-build plugin and is the input any language code
 * generator consumes. It is a plan, not a migration: applying it to a
 * database is out of scope (see the design document).
 */
public final class SqlSchema implements ToNode {
    /** The version of the {@code sql-schema.json} format. */
    public static final int VERSION = 1;

    private final List<SqlTable> tables;
    private final List<SqlCrudOperation> crudOperations;

    SqlSchema(List<SqlTable> tables, List<SqlCrudOperation> crudOperations) {
        this.tables = Collections.unmodifiableList(Objects.requireNonNull(tables));
        this.crudOperations = Collections.unmodifiableList(Objects.requireNonNull(crudOperations));
    }

    /**
     * @return Returns the tables of the schema, ordered by table name.
     */
    public List<SqlTable> getTables() {
        return tables;
    }

    /**
     * @return Returns the CRUD operations of the schema, ordered by operation
     *     shape ID.
     */
    public List<SqlCrudOperation> getCrudOperations() {
        return crudOperations;
    }

    @Override
    public Node toNode() {
        return Node.objectNodeBuilder()
                .withMember("version", VERSION)
                .withMember("tables",
                        Node.fromNodes(tables.stream()
                                .map(SqlTable::toNode)
                                .collect(Collectors.toList())))
                .withMember("crud",
                        Node.fromNodes(crudOperations.stream()
                                .map(SqlCrudOperation::toNode)
                                .collect(Collectors.toList())))
                .build();
    }
}
