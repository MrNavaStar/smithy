/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql.ddl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import software.amazon.smithy.sql.SqlColumn;
import software.amazon.smithy.sql.SqlForeignKey;
import software.amazon.smithy.sql.SqlIndex;
import software.amazon.smithy.sql.SqlSchema;
import software.amazon.smithy.sql.SqlTable;
import software.amazon.smithy.sql.ValueKind;
import software.amazon.smithy.sql.traits.OnDelete;

/**
 * Emits deterministic DDL statements for a {@link SqlSchema} in a given
 * {@link SqlDialect}.
 *
 * <p>DDL emission is emit-only: the output is a committed migration artifact
 * that is drift-checked against the model, not something this module applies
 * to a database.
 *
 * <p>Output ordering is deterministic:
 * <ul>
 *   <li>Tables are emitted in topological order of their foreign key
 *       dependencies (a table is emitted after every table it references),
 *       with alphabetical tie-breaking.</li>
 *   <li>Columns appear in projection order.</li>
 *   <li>Indexes are emitted after all tables, in table order then declaration
 *       order.</li>
 * </ul>
 */
public final class SqlDdlEmitter {
    private SqlDdlEmitter() {}

    /**
     * Emits DDL for the given schema.
     *
     * @param schema The schema to emit.
     * @param dialect The dialect to emit for.
     * @return Returns the DDL text, terminated by a newline.
     */
    public static String emit(SqlSchema schema, SqlDialect dialect) {
        Map<String, SqlTable> tablesByName = new LinkedHashMap<>();
        for (SqlTable table : schema.getTables()) {
            tablesByName.put(table.getName().toLowerCase(Locale.ROOT), table);
        }

        StringBuilder ddl = new StringBuilder();
        List<SqlTable> orderedTables = topLevelSort(schema, tablesByName);
        for (SqlTable table : orderedTables) {
            ddl.append(emitTable(table, tablesByName, dialect)).append('\n');
        }
        for (SqlTable table : orderedTables) {
            for (SqlIndex index : table.getIndexes()) {
                ddl.append(emitIndex(table, index, dialect)).append('\n');
            }
        }
        return ddl.toString();
    }

    /**
     * Orders tables so that a table is emitted after every table its foreign
     * keys reference (Kahn's algorithm with alphabetical tie-breaking).
     * Self-references do not constrain ordering.
     */
    private static List<SqlTable> topLevelSort(SqlSchema schema, Map<String, SqlTable> tablesByName) {
        Map<String, Set<String>> dependents = new HashMap<>();
        Map<String, Integer> inDegree = new HashMap<>();
        for (SqlTable table : schema.getTables()) {
            String key = table.getName().toLowerCase(Locale.ROOT);
            Set<String> tableDependencies = new TreeSet<>();
            for (SqlForeignKey foreignKey : table.getForeignKeys()) {
                String targetKey = foreignKey.getTable().toLowerCase(Locale.ROOT);
                if (!targetKey.equals(key) && tablesByName.containsKey(targetKey)) {
                    tableDependencies.add(targetKey);
                    dependents.computeIfAbsent(targetKey, name -> new TreeSet<>()).add(key);
                }
            }
            inDegree.put(key, tableDependencies.size());
        }

        TreeSet<String> ready = new TreeSet<>();
        for (Map.Entry<String, Integer> entry : inDegree.entrySet()) {
            if (entry.getValue() == 0) {
                ready.add(entry.getKey());
            }
        }

        List<SqlTable> result = new ArrayList<>();
        while (!ready.isEmpty()) {
            String key = ready.pollFirst();
            SqlTable table = tablesByName.get(key);
            if (table != null) {
                result.add(table);
            }
            for (String dependent : dependents.getOrDefault(key, new TreeSet<>())) {
                if (inDegree.merge(dependent, -1, Integer::sum) == 0) {
                    ready.add(dependent);
                }
            }
        }
        return result;
    }

    private static String emitTable(SqlTable table, Map<String, SqlTable> tablesByName, SqlDialect dialect) {
        StringBuilder statement = new StringBuilder();
        statement.append("CREATE TABLE ").append(dialect.tableReference(table)).append(" (\n");

        List<String> clauses = new ArrayList<>();
        for (SqlColumn column : table.getColumns()) {
            clauses.add("    " + emitColumn(column, dialect));
        }
        if (!table.getPrimaryKeys().isEmpty()) {
            String primaryKeys = table.getPrimaryKeys()
                    .stream()
                    .map(dialect::quoteIdentifier)
                    .collect(Collectors.joining(", "));
            clauses.add(String.format("    CONSTRAINT %s PRIMARY KEY (%s)",
                    dialect.quoteIdentifier(table.getName() + "_pkey"),
                    primaryKeys));
        }
        for (SqlColumn column : table.getColumns()) {
            if (!column.getEnumValues().isEmpty()) {
                String check = dialect.quoteIdentifier(column.getName())
                        + " IN (" + emitEnumValues(column, dialect) + ")";
                clauses.add(String.format("    CONSTRAINT %s CHECK (%s)",
                        dialect.quoteIdentifier(table.getName() + "_" + column.getName() + "_check"),
                        check));
            }
        }
        for (SqlForeignKey foreignKey : table.getForeignKeys()) {
            SqlTable referencedTable = tablesByName.get(foreignKey.getTable().toLowerCase(Locale.ROOT));
            String reference = referencedTable != null
                    ? dialect.tableReference(referencedTable)
                    : dialect.quoteIdentifier(foreignKey.getTable());
            clauses.add(String.format(
                    "    CONSTRAINT %s FOREIGN KEY (%s) REFERENCES %s (%s) ON DELETE %s",
                    dialect.quoteIdentifier(table.getName() + "_" + foreignKey.getColumn() + "_fkey"),
                    dialect.quoteIdentifier(foreignKey.getColumn()),
                    reference,
                    dialect.quoteIdentifier(foreignKey.getReferencedColumn()),
                    onDeleteSql(foreignKey.getOnDelete())));
        }
        statement.append(String.join(",\n", clauses)).append('\n');
        statement.append(");");
        return statement.toString();
    }

    private static String onDeleteSql(OnDelete onDelete) {
        switch (onDelete) {
            case CASCADE:
                return "CASCADE";
            case SET_NULL:
                return "SET NULL";
            case RESTRICT:
            default:
                return "RESTRICT";
        }
    }

    private static String emitColumn(SqlColumn column, SqlDialect dialect) {
        StringBuilder definition = new StringBuilder();
        definition.append(dialect.quoteIdentifier(column.getName()))
                .append(' ')
                .append(dialect.columnType(column));
        if (!column.isNullable()) {
            definition.append(" NOT NULL");
        }
        if (column.getDefaultLiteral().isPresent()) {
            definition.append(" DEFAULT ").append(dialect.defaultLiteral(column));
        } else if (column.getComputedDefault().isPresent()) {
            definition.append(" DEFAULT ").append(dialect.computedDefaultExpression(column));
        }
        return definition.toString();
    }

    private static String emitEnumValues(SqlColumn column, SqlDialect dialect) {
        if (column.getKind() == ValueKind.INTEGER) {
            return String.join(", ", column.getEnumValues());
        }
        return column.getEnumValues()
                .stream()
                .map(value -> "'" + value.replace("'", "''") + "'")
                .collect(Collectors.joining(", "));
    }

    private static String emitIndex(SqlTable table, SqlIndex index, SqlDialect dialect) {
        StringBuilder statement = new StringBuilder();
        statement.append(index.isUnique() ? "CREATE UNIQUE INDEX " : "CREATE INDEX ")
                .append(dialect.quoteIdentifier(index.getName()))
                .append(" ON ")
                .append(dialect.tableReference(table))
                .append(" (")
                .append(index.getColumns()
                        .stream()
                        .map(dialect::quoteIdentifier)
                        .collect(Collectors.joining(", ")))
                .append(");");
        return statement.toString();
    }
}
