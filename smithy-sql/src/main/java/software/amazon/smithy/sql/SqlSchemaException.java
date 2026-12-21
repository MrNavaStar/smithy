/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Thrown when a Smithy model cannot be planned into a SQL schema. The
 * exception carries every issue that was found, so a single failed build
 * reports all mapping problems at once instead of one at a time.
 */
public final class SqlSchemaException extends RuntimeException {
    private final List<SqlSchemaIssue> issues;

    public SqlSchemaException(List<SqlSchemaIssue> issues) {
        super("Unable to plan SQL schema: " + issues.stream()
                .map(SqlSchemaIssue::toString)
                .collect(Collectors.joining("; ")));
        this.issues = issues;
    }

    /**
     * @return Returns every issue that prevented planning.
     */
    public List<SqlSchemaIssue> getIssues() {
        return issues;
    }
}
