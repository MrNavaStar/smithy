/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql;

import java.util.Objects;
import software.amazon.smithy.model.node.Node;
import software.amazon.smithy.model.node.ToNode;
import software.amazon.smithy.model.shapes.ShapeId;
import software.amazon.smithy.sql.traits.CrudMode;

/**
 * A CRUD operation projected from an operation shape annotated with
 * {@code @smithy.sql#crud}.
 */
public final class SqlCrudOperation implements ToNode {
    private final ShapeId operationId;
    private final String tableName;
    private final CrudMode mode;

    SqlCrudOperation(ShapeId operationId, String tableName, CrudMode mode) {
        this.operationId = Objects.requireNonNull(operationId);
        this.tableName = Objects.requireNonNull(tableName);
        this.mode = Objects.requireNonNull(mode);
    }

    /**
     * @return Returns the ID of the CRUD operation shape.
     */
    public ShapeId getOperationId() {
        return operationId;
    }

    /**
     * @return Returns the name of the CRUDed table.
     */
    public String getTableName() {
        return tableName;
    }

    /**
     * @return Returns the CRUD mode of the operation.
     */
    public CrudMode getMode() {
        return mode;
    }

    @Override
    public Node toNode() {
        return Node.objectNodeBuilder()
                .withMember("operation", operationId.toString())
                .withMember("table", tableName)
                .withMember("mode", mode.getValue())
                .build();
    }
}
