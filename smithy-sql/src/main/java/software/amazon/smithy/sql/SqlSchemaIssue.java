/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql;

import java.util.Objects;
import software.amazon.smithy.model.SourceLocation;
import software.amazon.smithy.model.shapes.ShapeId;

/**
 * A single problem found while planning a SQL schema from a Smithy model.
 * Every issue is fatal: the build fails rather than silently generating a
 * schema that differs from the model's intent.
 */
public final class SqlSchemaIssue {
    private final ShapeId shapeId;
    private final String message;
    private final SourceLocation sourceLocation;

    public SqlSchemaIssue(ShapeId shapeId, String message, SourceLocation sourceLocation) {
        this.shapeId = Objects.requireNonNull(shapeId);
        this.message = Objects.requireNonNull(message);
        this.sourceLocation = sourceLocation == null ? SourceLocation.NONE : sourceLocation;
    }

    /**
     * @return Returns the shape the issue is reported against.
     */
    public ShapeId getShapeId() {
        return shapeId;
    }

    /**
     * @return Returns the human-readable description of the problem.
     */
    public String getMessage() {
        return message;
    }

    /**
     * @return Returns the source location of the offending construct, or
     *     {@link SourceLocation#NONE} when unknown.
     */
    public SourceLocation getSourceLocation() {
        return sourceLocation;
    }

    @Override
    public String toString() {
        return shapeId + ": " + message;
    }
}
