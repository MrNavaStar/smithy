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
 * The SQLite dialect.
 *
 * <p>SQLite is dynamically typed and has five storage classes
 * (NULL, INTEGER, REAL, TEXT, BLOB), so the type mapping favors the storage
 * class each value naturally lives in: UUIDs, timestamps, and JSON documents
 * are stored as TEXT, booleans as INTEGER. Length-qualified strings are also
 * emitted as TEXT because SQLite ignores type lengths.
 *
 * <p>Identifiers are quoted with double quotes only when required: reserved
 * words or identifiers outside the unquoted-identifier pattern.
 */
public final class SqliteDialect implements SqlDialect {
    public static final String NAME = "sqlite";

    /**
     * SQLite reserved keywords that must be quoted when used as identifiers.
     * The list follows the SQLite keyword documentation; keywords are matched
     * case-insensitively.
     */
    private static final Set<String> RESERVED_WORDS = new HashSet<>(Arrays.asList(
            "abort",
            "action",
            "add",
            "after",
            "all",
            "alter",
            "always",
            "analyze",
            "and",
            "as",
            "asc",
            "attach",
            "autoincrement",
            "before",
            "begin",
            "between",
            "by",
            "cascade",
            "case",
            "cast",
            "check",
            "collate",
            "column",
            "commit",
            "conflict",
            "constraint",
            "create",
            "cross",
            "current",
            "current_date",
            "current_time",
            "current_timestamp",
            "database",
            "default",
            "deferrable",
            "deferred",
            "delete",
            "desc",
            "detach",
            "distinct",
            "do",
            "drop",
            "each",
            "else",
            "end",
            "escape",
            "except",
            "exclude",
            "exclusive",
            "exists",
            "explain",
            "fail",
            "filter",
            "first",
            "following",
            "for",
            "foreign",
            "from",
            "full",
            "generated",
            "glob",
            "group",
            "groups",
            "having",
            "if",
            "ignore",
            "immediate",
            "in",
            "index",
            "indexed",
            "initially",
            "inner",
            "insert",
            "instead",
            "intersect",
            "into",
            "is",
            "isnull",
            "join",
            "key",
            "last",
            "left",
            "like",
            "limit",
            "match",
            "materialized",
            "natural",
            "no",
            "not",
            "nothing",
            "notnull",
            "null",
            "nulls",
            "of",
            "offset",
            "on",
            "or",
            "order",
            "others",
            "outer",
            "over",
            "partition",
            "plan",
            "pragma",
            "preceding",
            "primary",
            "query",
            "raise",
            "range",
            "recursive",
            "references",
            "regexp",
            "reindex",
            "release",
            "rename",
            "replace",
            "restrict",
            "returning",
            "right",
            "rollback",
            "row",
            "rows",
            "savepoint",
            "select",
            "set",
            "table",
            "temp",
            "temporary",
            "then",
            "ties",
            "to",
            "transaction",
            "trigger",
            "unbounded",
            "union",
            "unique",
            "update",
            "using",
            "vacuum",
            "values",
            "view",
            "virtual",
            "when",
            "where",
            "window",
            "with",
            "without"));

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
            // SQLite has no native UUID, timestamp, or JSON storage class;
            // their canonical TEXT representations are used instead.
            case UUID:
                return "text";
            case STRING:
                return "text";
            case INTEGER:
            case LONG:
                return "integer";
            case BOOLEAN:
                return "integer";
            case TIMESTAMP:
                return "text";
            case JSON:
                return "text";
            case BLOB:
                return "blob";
            case FLOAT:
            case DOUBLE:
                return "real";
            default:
                throw new IllegalStateException("Unknown value kind: " + column.getKind());
        }
    }

    @Override
    public String computedDefaultExpression(SqlColumn column) {
        switch (column.getComputedDefault().get()) {
            case "uuid4":
                // SQLite has no UUID function; assemble a v4-shaped UUID from
                // randomblob() with the fixed nibbles and variant bits burned
                // in. Expression defaults require parentheses and SQLite
                // 3.31+; the expression is re-evaluated for every insert.
                return "("
                        + "lower(hex(randomblob(4))) || '-'"
                        + " || lower(hex(randomblob(2))) || '-4'"
                        + " || substr(lower(hex(randomblob(2))), 2)"
                        + " || '-'"
                        + " || substr('89ab', abs(random()) % 4 + 1, 1)"
                        + " || substr(lower(hex(randomblob(2))), 2)"
                        + " || '-'"
                        + " || lower(hex(randomblob(6)))"
                        + ")";
            case "now":
                // Keyword default; second-precision UTC text, no parentheses.
                return "CURRENT_TIMESTAMP";
            default:
                throw new IllegalStateException("Unknown computed default: " + column.getComputedDefault().get());
        }
    }
}
