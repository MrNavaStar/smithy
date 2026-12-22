/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql.ddl;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import software.amazon.smithy.sql.SqlColumn;
import software.amazon.smithy.sql.SqlNaming;

/**
 * The PostgreSQL dialect.
 *
 * <p>Identifiers are quoted only when required: when they are not made of
 * lowercase letters, digits, and underscores (starting with a letter or
 * underscore), or when they are PostgreSQL reserved words.
 */
public final class PostgresDialect implements SqlDialect {
    public static final String NAME = "postgres";

    /**
     * PostgreSQL reserved words that must be quoted when used as identifiers.
     * Reserved words that are also non-reserved (e.g., {@code abstract}) are
     * omitted; they can be used unquoted.
     */
    private static final Set<String> RESERVED_WORDS = new HashSet<>(Arrays.asList(
            "all",
            "analyse",
            "analyze",
            "and",
            "any",
            "array",
            "as",
            "asc",
            "asymmetric",
            "authorization",
            "between",
            "binary",
            "both",
            "case",
            "cast",
            "check",
            "column",
            "constraint",
            "create",
            "cross",
            "current_catalog",
            "current_date",
            "current_role",
            "current_time",
            "current_timestamp",
            "current_user",
            "default",
            "deferrable",
            "desc",
            "distinct",
            "do",
            "else",
            "end",
            "except",
            "exists",
            "false",
            "fetch",
            "filter",
            "for",
            "foreign",
            "from",
            "full",
            "grant",
            "group",
            "having",
            "ilike",
            "in",
            "initially",
            "inner",
            "insert",
            "intersect",
            "into",
            "is",
            "isnull",
            "join",
            "lateral",
            "leading",
            "left",
            "like",
            "limit",
            "localtime",
            "localtimestamp",
            "natural",
            "not",
            "notnull",
            "null",
            "offset",
            "on",
            "only",
            "or",
            "order",
            "outer",
            "overlaps",
            "placing",
            "primary",
            "references",
            "returning",
            "right",
            "select",
            "session_user",
            "set",
            "similar",
            "some",
            "symmetric",
            "table",
            "then",
            "true",
            "union",
            "unique",
            "user",
            "using",
            "variadic",
            "when",
            "where",
            "window",
            "with"));

    @Override
    public String getName() {
        return NAME;
    }

    @Override
    public String quoteIdentifier(String identifier) {
        if (RESERVED_WORDS.contains(identifier.toLowerCase(Locale.ROOT))
                || !SqlNaming.UNQUOTED_IDENTIFIER.matcher(identifier).matches()) {
            return "\"" + identifier.replace("\"", "\"\"") + "\"";
        }
        return identifier;
    }

    @Override
    public String columnType(SqlColumn column) {
        if (column.getSqlType().isPresent()) {
            return column.getSqlType().get();
        }
        switch (column.getKind()) {
            case UUID:
                return "uuid";
            case STRING:
                return column.getVarcharLength()
                        .map(length -> "varchar(" + length + ")")
                        .orElse("text");
            case INTEGER:
                return "integer";
            case LONG:
                return "bigint";
            case BOOLEAN:
                return "boolean";
            case TIMESTAMP:
                return "timestamptz";
            case JSON:
                return "jsonb";
            case BLOB:
                return "bytea";
            case FLOAT:
                return "real";
            case DOUBLE:
                return "double precision";
            default:
                throw new IllegalStateException("Unknown value kind: " + column.getKind());
        }
    }

    @Override
    public String computedDefaultExpression(SqlColumn column) {
        // gen_random_uuid() is built in since PostgreSQL 13; now() is the
        // transaction-start timestamp, evaluated per row insert.
        switch (column.getComputedDefault().get()) {
            case "uuid4":
                return "gen_random_uuid()";
            case "now":
                return "now()";
            default:
                throw new IllegalStateException("Unknown computed default: " + column.getComputedDefault().get());
        }
    }
}
