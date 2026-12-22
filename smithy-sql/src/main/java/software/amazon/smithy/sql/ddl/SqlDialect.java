/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql.ddl;

import software.amazon.smithy.sql.SqlColumn;
import software.amazon.smithy.sql.SqlTable;
import software.amazon.smithy.sql.ValueKind;

/**
 * The dialect-specific pieces of DDL emission. Implementations answer
 * questions like "which type does this column get?", "when does an
 * identifier need quoting?", and "how does this dialect spell a literal
 * default?"; {@code SqlDdlEmitter} assembles the statements.
 */
public interface SqlDialect {
    /**
     * Gets the display name of the dialect (e.g., {@code "postgres"}), used
     * to select a dialect by name in build settings.
     *
     * @return Returns the dialect name.
     */
    String getName();

    /**
     * Quotes an identifier (table, column, index, constraint name) if and
     * only if the dialect requires it: reserved words and identifiers that
     * do not match the dialect's unquoted identifier pattern must be quoted.
     *
     * @param identifier The identifier to quote.
     * @return Returns the identifier, quoted if necessary.
     */
    String quoteIdentifier(String identifier);

    /**
     * Gets the SQL type of a column.
     *
     * @param column The column to type.
     * @return Returns the dialect-specific type name.
     */
    String columnType(SqlColumn column);

    /**
     * Gets the table reference used in {@code CREATE TABLE}, {@code
     * REFERENCES} clauses, and index statements, including any schema
     * qualifier.
     *
     * @param table The referenced table.
     * @return Returns the qualified, quoted table reference.
     */
    default String tableReference(SqlTable table) {
        StringBuilder reference = new StringBuilder();
        table.getSchema().ifPresent(schema -> reference.append(quoteIdentifier(schema)).append('.'));
        reference.append(quoteIdentifier(table.getName()));
        return reference.toString();
    }

    /**
     * Renders the {@code DEFAULT} literal for a column. Numeric and boolean
     * defaults are emitted bare; every other value is a single-quoted string
     * literal with embedded quotes doubled.
     *
     * @param column The column whose default literal to render.
     * @return Returns the literal text for the {@code DEFAULT} clause.
     */
    default String defaultLiteral(SqlColumn column) {
        String value = column.getDefaultLiteral().get();
        ValueKind kind = column.getKind();
        if (kind == ValueKind.INTEGER || kind == ValueKind.LONG || kind == ValueKind.BOOLEAN) {
            return value;
        }
        return "'" + value.replace("'", "''") + "'";
    }

    /**
     * Renders the {@code DEFAULT} expression for a computed server default
     * ({@code uuid4} or {@code now}). The returned text is appended after the
     * {@code DEFAULT} keyword in the column definition. Dialects that require
     * parenthesised expression defaults, or that spell the timestamp default as
     * a bare keyword, fold that punctuation into the returned text.
     *
     * @param column The column whose computed default to render.
     * @return Returns the expression text for the {@code DEFAULT} clause.
     */
    String computedDefaultExpression(SqlColumn column);
}
