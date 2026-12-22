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
import software.amazon.smithy.sql.ValueKind;

/**
 * The MariaDB dialect.
 *
 * <p>MariaDB has no native UUID or boolean type, so UUIDs are stored as
 * {@code CHAR(36)} and booleans as {@code BOOLEAN} (an alias for
 * {@code TINYINT(1)}); boolean {@code DEFAULT} literals are therefore
 * rendered as {@code 1} and {@code 0}. Timestamps use {@code DATETIME}
 * rather than {@code TIMESTAMP} to avoid the 2038Limit and session time
 * zone conversions.
 *
 * <p>Computed defaults rely on MariaDB 11.7+ features: {@code UUID_v4()}
 * for {@code uuid4} (expression defaults must be parenthesised) and the
 * {@code CURRENT_TIMESTAMP} keyword for {@code now}.
 *
 * <p>Identifiers are quoted with backticks only when required: reserved
 * words or identifiers outside the unquoted-identifier pattern.
 */
public final class MariaDbDialect implements SqlDialect {
    public static final String NAME = "mariadb";

    /**
     * MariaDB reserved words that must be quoted when used as identifiers.
     * Reserved words are matched case-insensitively.
     */
    private static final Set<String> RESERVED_WORDS = new HashSet<>(Arrays.asList(
            "add",
            "all",
            "alter",
            "analyze",
            "and",
            "as",
            "asc",
            "before",
            "binary",
            "blob",
            "both",
            "by",
            "call",
            "cascade",
            "case",
            "change",
            "char",
            "character",
            "check",
            "collate",
            "column",
            "condition",
            "constraint",
            "continue",
            "convert",
            "create",
            "cross",
            "cube",
            "cume_dist",
            "database",
            "databases",
            "day_hour",
            "day_microsecond",
            "day_minute",
            "day_second",
            "dec",
            "decimal",
            "declare",
            "default",
            "delayed",
            "delete",
            "dense_rank",
            "desc",
            "describe",
            "deterministic",
            "distinct",
            "distinctrow",
            "div",
            "double",
            "drop",
            "dual",
            "each",
            "else",
            "elseif",
            "empty",
            "enclosed",
            "escaped",
            "except",
            "exists",
            "exit",
            "fetch",
            "first_value",
            "float",
            "float4",
            "float8",
            "for",
            "force",
            "foreign",
            "from",
            "fulltext",
            "function",
            "generated",
            "grant",
            "group",
            "grouping",
            "groups",
            "having",
            "high_priority",
            "hour_microsecond",
            "hour_minute",
            "hour_second",
            "if",
            "ignore",
            "in",
            "index",
            "infile",
            "inner",
            "inout",
            "insensitive",
            "insert",
            "int",
            "int1",
            "int2",
            "int3",
            "int4",
            "int8",
            "integer",
            "intersect",
            "interval",
            "into",
            "io_after_gtids",
            "io_before_gtids",
            "is",
            "iterate",
            "join",
            "json_table",
            "key",
            "keys",
            "kill",
            "lag",
            "last_value",
            "lateral",
            "lead",
            "leading",
            "leave",
            "left",
            "like",
            "limit",
            "linear",
            "lines",
            "localtime",
            "localtimestamp",
            "lock",
            "long",
            "loop",
            "low_priority",
            "master_bind",
            "master_ssl_verify_server_cert",
            "match",
            "maxvalue",
            "mediumint",
            "middleint",
            "minute_microsecond",
            "minute_second",
            "mod",
            "modifies",
            "natural",
            "no_write_to_binlog",
            "not",
            "nth_value",
            "ntile",
            "null",
            "numeric",
            "of",
            "on",
            "optimize",
            "optimizer_costs",
            "option",
            "optionally",
            "or",
            "order",
            "out",
            "outer",
            "outfile",
            "over",
            "partition",
            "percent_rank",
            "plugins",
            "precision",
            "primary",
            "procedure",
            "purge",
            "range",
            "rank",
            "read",
            "reads",
            "read_write",
            "real",
            "recursive",
            "reference",
            "references",
            "regexp",
            "release",
            "rename",
            "repeat",
            "replace",
            "require",
            "resignal",
            "restrict",
            "return",
            "revoke",
            "right",
            "rlike",
            "row",
            "rows",
            "row_number",
            "schema",
            "schemas",
            "second_microsecond",
            "select",
            "sensitive",
            "separator",
            "set",
            "show",
            "signal",
            "smallint",
            "spatial",
            "specific",
            "sql",
            "sqlexception",
            "sqlstate",
            "sqlwarning",
            "sql_big_result",
            "sql_calc_found_rows",
            "sql_small_result",
            "ssl",
            "starting",
            "stored",
            "straight_join",
            "system",
            "table",
            "terminated",
            "then",
            "tinyint",
            "to",
            "trailing",
            "trigger",
            "true",
            "undo",
            "union",
            "unique",
            "unlock",
            "unsigned",
            "update",
            "usage",
            "use",
            "using",
            "utc_date",
            "utc_time",
            "utc_timestamp",
            "values",
            "varbinary",
            "varchar",
            "varcharacter",
            "varying",
            "when",
            "where",
            "while",
            "window",
            "with",
            "write",
            "xor",
            "year_month",
            "zerofill"));

    @Override
    public String getName() {
        return NAME;
    }

    @Override
    public String quoteIdentifier(String identifier) {
        if (RESERVED_WORDS.contains(identifier.toLowerCase(Locale.ROOT))
                || !SqlNaming.UNQUOTED_IDENTIFIER.matcher(identifier).matches()) {
            return "`" + identifier.replace("`", "``") + "`";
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
                return "char(36)";
            case STRING:
                return column.getVarcharLength()
                        .map(length -> "varchar(" + length + ")")
                        .orElse("varchar(255)");
            case INTEGER:
                return "int";
            case LONG:
                return "bigint";
            case BOOLEAN:
                return "boolean";
            case TIMESTAMP:
                return "datetime";
            case JSON:
                return "json";
            case BLOB:
                return "blob";
            case FLOAT:
                return "float";
            case DOUBLE:
                return "double";
            default:
                throw new IllegalStateException("Unknown value kind: " + column.getKind());
        }
    }

    @Override
    public String defaultLiteral(SqlColumn column) {
        // BOOLEAN is an alias for TINYINT(1); render its defaults as the
        // integer literals every MariaDB version accepts unambiguously.
        if (column.getKind() == ValueKind.BOOLEAN) {
            return "true".equalsIgnoreCase(column.getDefaultLiteral().get()) ? "1" : "0";
        }
        return SqlDialect.super.defaultLiteral(column);
    }

    @Override
    public String computedDefaultExpression(SqlColumn column) {
        switch (column.getComputedDefault().get()) {
            case "uuid4":
                // UUID_v4() is available from MariaDB 11.7 and returns the
                // canonical lowercase hyphenated form; expression defaults
                // must be parenthesised.
                return "(UUID_v4())";
            case "now":
                // Keyword default; no parentheses.
                return "CURRENT_TIMESTAMP";
            default:
                throw new IllegalStateException("Unknown computed default: " + column.getComputedDefault().get());
        }
    }
}
