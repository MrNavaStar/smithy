/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql.ddl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import software.amazon.smithy.sql.SqlColumn;
import software.amazon.smithy.sql.SqlSchema;
import software.amazon.smithy.sql.SqlSchemaPlanner;
import software.amazon.smithy.sql.TestModels;
import software.amazon.smithy.sql.ValueKind;

public class SqlDdlEmitterTest {
    private final SqlSchema schema = SqlSchemaPlanner.plan(TestModels.bistroModel());

    @Test
    public void emitsDeterministicDdl() {
        String expected = loadExpected("expected/bistro-ddl.sql");
        assertEquals(expected, SqlDdlEmitter.emit(schema, new PostgresDialect()));
    }

    @Test
    public void emitsSqliteDdl() {
        String expected = loadExpected("expected/bistro-ddl-sqlite.sql");
        assertEquals(expected, SqlDdlEmitter.emit(schema, new SqliteDialect()));
    }

    @Test
    public void emitsMariaDbDdl() {
        String expected = loadExpected("expected/bistro-ddl-mariadb.sql");
        assertEquals(expected, SqlDdlEmitter.emit(schema, new MariaDbDialect()));
    }

    @Test
    public void emitsStableOutputOnRepeatedRuns() {
        String first = SqlDdlEmitter.emit(schema, new PostgresDialect());
        String second = SqlDdlEmitter.emit(schema, new PostgresDialect());
        assertEquals(first, second);
    }

    @Test
    public void ordersTablesAfterTheirForeignKeysReference() {
        String ddl = SqlDdlEmitter.emit(schema, new PostgresDialect());
        assertTrue(ddl.indexOf("CREATE TABLE restaurants") < ddl.indexOf("CREATE TABLE menus"));
        assertTrue(ddl.indexOf("CREATE TABLE menus") < ddl.indexOf("CREATE TABLE menu_items"));
        assertTrue(ddl.indexOf("CREATE TABLE menu_items") < ddl.indexOf("CREATE TABLE orders"));
        assertTrue(ddl.indexOf("CREATE TABLE customers") < ddl.indexOf("CREATE TABLE orders"));
        // Indexes are emitted after every table.
        assertTrue(ddl.indexOf("CREATE TABLE orders") < ddl.indexOf("CREATE UNIQUE INDEX"));
    }

    @Test
    public void quotesReservedWordsAndNonUnquotedIdentifiers() {
        PostgresDialect dialect = new PostgresDialect();
        assertEquals("\"user\"", dialect.quoteIdentifier("user"));
        assertEquals("\"Order\"", dialect.quoteIdentifier("Order"));
        assertEquals("\"select\"", dialect.quoteIdentifier("select"));
        assertEquals("\"1leading\"", dialect.quoteIdentifier("1leading"));
        assertEquals("restaurants", dialect.quoteIdentifier("restaurants"));
        assertEquals("max_capacity", dialect.quoteIdentifier("max_capacity"));
        assertEquals("_leading", dialect.quoteIdentifier("_leading"));
    }

    @Test
    public void mapsValueKindsToPostgresTypes() {
        PostgresDialect dialect = new PostgresDialect();
        assertEquals("uuid", dialect.columnType(column(ValueKind.UUID)));
        assertEquals("text", dialect.columnType(column(ValueKind.STRING)));
        assertEquals("varchar(10)",
                dialect.columnType(SqlColumn.builder()
                        .name("c")
                        .memberName("c")
                        .kind(ValueKind.STRING)
                        .varcharLength(10L)
                        .build()));
        assertEquals("integer", dialect.columnType(column(ValueKind.INTEGER)));
        assertEquals("bigint", dialect.columnType(column(ValueKind.LONG)));
        assertEquals("boolean", dialect.columnType(column(ValueKind.BOOLEAN)));
        assertEquals("timestamptz", dialect.columnType(column(ValueKind.TIMESTAMP)));
        assertEquals("jsonb", dialect.columnType(column(ValueKind.JSON)));
        assertEquals("bytea", dialect.columnType(column(ValueKind.BLOB)));
        assertEquals("real", dialect.columnType(column(ValueKind.FLOAT)));
        assertEquals("double precision", dialect.columnType(column(ValueKind.DOUBLE)));
    }

    @Test
    public void mapsValueKindsToSqliteTypes() {
        SqliteDialect dialect = new SqliteDialect();
        assertEquals("text", dialect.columnType(column(ValueKind.UUID)));
        assertEquals("text", dialect.columnType(column(ValueKind.STRING)));
        assertEquals("text", dialect.columnType(column(ValueKind.TIMESTAMP)));
        assertEquals("text", dialect.columnType(column(ValueKind.JSON)));
        assertEquals("integer", dialect.columnType(column(ValueKind.INTEGER)));
        assertEquals("integer", dialect.columnType(column(ValueKind.LONG)));
        assertEquals("integer", dialect.columnType(column(ValueKind.BOOLEAN)));
        assertEquals("blob", dialect.columnType(column(ValueKind.BLOB)));
        assertEquals("real", dialect.columnType(column(ValueKind.FLOAT)));
        assertEquals("real", dialect.columnType(column(ValueKind.DOUBLE)));
    }

    @Test
    public void mapsValueKindsToMariaDbTypes() {
        MariaDbDialect dialect = new MariaDbDialect();
        assertEquals("char(36)", dialect.columnType(column(ValueKind.UUID)));
        assertEquals("varchar(255)", dialect.columnType(column(ValueKind.STRING)));
        assertEquals("varchar(10)",
                dialect.columnType(SqlColumn.builder()
                        .name("c")
                        .memberName("c")
                        .kind(ValueKind.STRING)
                        .varcharLength(10L)
                        .build()));
        assertEquals("int", dialect.columnType(column(ValueKind.INTEGER)));
        assertEquals("bigint", dialect.columnType(column(ValueKind.LONG)));
        assertEquals("boolean", dialect.columnType(column(ValueKind.BOOLEAN)));
        assertEquals("datetime", dialect.columnType(column(ValueKind.TIMESTAMP)));
        assertEquals("json", dialect.columnType(column(ValueKind.JSON)));
        assertEquals("blob", dialect.columnType(column(ValueKind.BLOB)));
        assertEquals("float", dialect.columnType(column(ValueKind.FLOAT)));
        assertEquals("double", dialect.columnType(column(ValueKind.DOUBLE)));
    }

    @Test
    public void quotesWithDialectSpecificQuoteCharacters() {
        // `user` is not reserved in MariaDB or SQLite (the mysql.user system
        // table is named `user` unquoted); `order` is reserved everywhere.
        assertEquals("`order`", new MariaDbDialect().quoteIdentifier("order"));
        assertEquals("`Order`", new MariaDbDialect().quoteIdentifier("Order"));
        assertEquals("restaurants", new MariaDbDialect().quoteIdentifier("restaurants"));

        assertEquals("\"group\"", new SqliteDialect().quoteIdentifier("group"));
        assertEquals("\"select\"", new SqliteDialect().quoteIdentifier("select"));
        assertEquals("restaurants", new SqliteDialect().quoteIdentifier("restaurants"));
    }

    @Test
    public void rendersDialectSpecificBooleanDefaults() {
        SqlColumn booleanColumn = SqlColumn.builder()
                .name("is_refundable")
                .memberName("isRefundable")
                .kind(ValueKind.BOOLEAN)
                .defaultLiteral("true")
                .build();
        // Postgres and SQLite have boolean literals; MariaDB renders 1/0 because
        // BOOLEAN is an alias for TINYINT(1).
        assertEquals("true", new PostgresDialect().defaultLiteral(booleanColumn));
        assertEquals("true", new SqliteDialect().defaultLiteral(booleanColumn));
        assertEquals("1", new MariaDbDialect().defaultLiteral(booleanColumn));
    }

    @Test
    public void rendersComputedDefaultsPerDialect() {
        SqlColumn uuidColumn = SqlColumn.builder()
                .name("id")
                .memberName("id")
                .kind(ValueKind.UUID)
                .computedDefault("uuid4")
                .build();
        SqlColumn timestampColumn = SqlColumn.builder()
                .name("created_at")
                .memberName("createdAt")
                .kind(ValueKind.TIMESTAMP)
                .computedDefault("now")
                .build();

        assertEquals("gen_random_uuid()", new PostgresDialect().computedDefaultExpression(uuidColumn));
        assertEquals("now()", new PostgresDialect().computedDefaultExpression(timestampColumn));

        assertEquals("CURRENT_TIMESTAMP", new SqliteDialect().computedDefaultExpression(timestampColumn));
        assertTrue(new SqliteDialect().computedDefaultExpression(uuidColumn).startsWith("("));

        assertEquals("(UUID_v4())", new MariaDbDialect().computedDefaultExpression(uuidColumn));
        assertEquals("CURRENT_TIMESTAMP", new MariaDbDialect().computedDefaultExpression(timestampColumn));
    }

    private static SqlColumn column(ValueKind kind) {
        return SqlColumn.builder().name("c").memberName("c").kind(kind).build();
    }

    private static String loadExpected(String resource) {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                SqlDdlEmitterTest.class.getResourceAsStream("/software/amazon/smithy/sql/ddl/" + resource),
                StandardCharsets.UTF_8))) {
            return reader.lines().collect(Collectors.joining("\n")) + "\n";
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Unable to load expected DDL: " + resource, e);
        }
    }
}
