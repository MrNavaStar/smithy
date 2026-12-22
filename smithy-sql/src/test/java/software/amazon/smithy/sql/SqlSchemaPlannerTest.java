/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import software.amazon.smithy.model.Model;
import software.amazon.smithy.sql.traits.OnDelete;

public class SqlSchemaPlannerTest {
    private final SqlSchema schema = SqlSchemaPlanner.plan(TestModels.bistroModel());

    private SqlTable table(String name) {
        return schema.getTables()
                .stream()
                .filter(candidate -> candidate.getName().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No table named " + name));
    }

    private SqlColumn column(SqlTable table, String name) {
        return table.getColumns()
                .stream()
                .filter(candidate -> candidate.getName().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No column named " + name + " in " + table.getName()));
    }

    @Test
    public void plansEveryTabledShape() {
        List<String> tableNames = schema.getTables()
                .stream()
                .map(SqlTable::getName)
                .collect(Collectors.toList());
        assertEquals(ListUtils.of("customers", "menu_items", "menus", "orders", "restaurants"), tableNames);
    }

    @Test
    public void flattensNestedStructuresWithSnakeCasePrefixes() {
        SqlTable restaurants = table("restaurants");
        SqlColumn city = column(restaurants, "address_city");
        assertEquals("city", city.getMemberName());
        assertEquals(ValueKind.STRING, city.getKind());
        assertFalse(city.isNullable());

        SqlColumn state = column(restaurants, "address_state");
        assertEquals(Optional.of(2L), state.getVarcharLength());
    }

    @Test
    public void mapsTypesAndNullability() {
        SqlTable restaurants = table("restaurants");
        assertEquals(ValueKind.UUID, column(restaurants, "id").getKind());
        assertEquals(ValueKind.TIMESTAMP, column(restaurants, "opened_at").getKind());
        assertEquals(ValueKind.JSON, column(restaurants, "amenities").getKind());
        assertTrue(column(restaurants, "opened_at").isNullable());
        assertTrue(column(restaurants, "amenities").isNullable());
        assertFalse(column(restaurants, "name").isNullable());
    }

    @Test
    public void userSqlTypeOverridesDerivedType() {
        assertEquals("smallint", column(table("restaurants"), "max_capacity").getSqlType().orElse(null));
    }

    @Test
    public void moneyStructFlattensAsOrdinaryValueObject() {
        SqlTable orders = table("orders");
        SqlColumn amount = column(orders, "price_amount");
        assertEquals(ValueKind.LONG, amount.getKind());
        SqlColumn currency = column(orders, "price_currency");
        assertEquals(ValueKind.STRING, currency.getKind());
        assertFalse(currency.getSqlType().isPresent());
    }

    @Test
    public void enumsMapToStringWithWireValuesInDeclarationOrder() {
        SqlColumn tier = column(table("customers"), "membership_tier");
        assertEquals(ValueKind.STRING, tier.getKind());
        assertEquals(ListUtils.of("bronze", "silver", "gold"), tier.getEnumValues());

        SqlColumn tableNumber = column(table("orders"), "table_number");
        assertEquals(ValueKind.INTEGER, tableNumber.getKind());
        assertEquals(ListUtils.of("1", "2", "3"), tableNumber.getEnumValues());
    }

    @Test
    public void primaryKeysDefaultToIdAndSupportCompositeKeys() {
        assertEquals(ListUtils.of("id"), table("restaurants").getPrimaryKeys());
        assertEquals(ListUtils.of("customer", "menu_item"), table("orders").getPrimaryKeys());
    }

    @Test
    public void resolvesForeignKeys() {
        SqlTable customers = table("customers");
        List<SqlForeignKey> foreignKeys = customers.getForeignKeys();
        assertEquals(2, foreignKeys.size());

        SqlForeignKey homeRestaurant = foreignKeys.get(0);
        assertEquals("home_restaurant", homeRestaurant.getColumn());
        assertEquals("restaurants", homeRestaurant.getTable());
        assertEquals("id", homeRestaurant.getReferencedColumn());
        assertEquals(OnDelete.RESTRICT, homeRestaurant.getOnDelete());

        SqlForeignKey favoriteRestaurant = foreignKeys.get(1);
        assertEquals("favorite_restaurant", favoriteRestaurant.getColumn());
        assertEquals(OnDelete.SET_NULL, favoriteRestaurant.getOnDelete());
    }

    @Test
    public void resolvesIndexesWithGeneratedAndExplicitNames() {
        List<SqlIndex> restaurantsIndexes = table("restaurants").getIndexes();
        assertEquals(2, restaurantsIndexes.size());
        assertEquals("restaurants_name_idx", restaurantsIndexes.get(0).getName());
        assertTrue(restaurantsIndexes.get(0).isUnique());
        assertEquals(ListUtils.of("name"), restaurantsIndexes.get(0).getColumns());
        assertEquals("restaurants_opening_idx", restaurantsIndexes.get(1).getName());
        assertFalse(restaurantsIndexes.get(1).isUnique());
    }

    @Test
    public void computedAndLiteralServerDefaults() {
        assertEquals("uuid4", column(table("restaurants"), "id").getComputedDefault().orElse(null));
        assertEquals("now", column(table("restaurants"), "created_at").getComputedDefault().orElse(null));
        assertEquals("pending", column(table("orders"), "status").getDefaultLiteral().orElse(null));
        assertEquals("true", column(table("orders"), "is_refundable").getDefaultLiteral().orElse(null));
        assertFalse(column(table("orders"), "status").getComputedDefault().isPresent());
    }

    @Test
    public void plansCrudOperations() {
        List<String> crud = schema.getCrudOperations()
                .stream()
                .map(operation -> operation.getOperationId().toString() + ":" + operation.getMode().getValue())
                .collect(Collectors.toList());
        assertEquals(ListUtils.of(
                "com.example.bistro#CreateCustomer:create",
                "com.example.bistro#GetCustomer:get",
                "com.example.bistro#UpdateCustomer:update",
                "com.example.bistro#UpsertRestaurant:upsert"), crud);
    }

    @Test
    public void validModelHasNoIssues() {
        assertTrue(SqlSchemaPlanner.issues(TestModels.bistroModel()).isEmpty());
    }

    @Test
    public void rejectsInvalidIdentifiers() {
        Model badModel = Model.assembler(SqlSchemaPlannerTest.class.getClassLoader())
                .discoverModels(SqlSchemaPlannerTest.class.getClassLoader())
                .addUnparsedModel("bad-identifiers.smithy",
                        "$version: \"2.0\"\n"
                                + "namespace smithy.example\n"
                                + "use smithy.sql#table\n"
                                + "use smithy.sql#column\n"
                                + "@table(name: \"widgets; DROP TABLE widgets\")\n"
                                + "structure Widget {\n"
                                + "    @required\n"
                                + "    @column(name: \"bad name\")\n"
                                + "    id: String\n"
                                + "}\n")
                .assemble()
                .getResult()
                .orElseThrow(() -> new AssertionError("expected a model"));

        List<String> messages = SqlSchemaPlanner.issues(badModel)
                .stream()
                .map(SqlSchemaIssue::getMessage)
                .collect(Collectors.toList());
        assertEquals(2, messages.size());
        assertTrue(
                messages.get(0).startsWith("Table name `widgets; DROP TABLE widgets` is not a valid SQL identifier"));
        assertTrue(messages.get(1).startsWith("Column name `bad name` from the `column` trait on member `id`"));

        assertThrows(SqlSchemaException.class, () -> SqlSchemaPlanner.plan(badModel));
    }

    @Test
    public void acceptsIdentifiersPostgresAcceptsUnquoted() {
        Model model = Model.assembler(SqlSchemaPlannerTest.class.getClassLoader())
                .discoverModels(SqlSchemaPlannerTest.class.getClassLoader())
                .addUnparsedModel("good-identifiers.smithy",
                        "$version: \"2.0\"\n"
                                + "namespace smithy.example\n"
                                + "use smithy.sql#table\n"
                                + "use smithy.sql#column\n"
                                + "@table(name: \"_widgets_2\")\n"
                                + "structure Widget {\n"
                                + "    @required\n"
                                + "    @column(name: \"_id\")\n"
                                + "    id: String\n"
                                + "}\n")
                .assemble()
                .getResult()
                .orElseThrow(() -> new AssertionError("expected a model"));
        assertTrue(SqlSchemaPlanner.issues(model).isEmpty());
    }

    /** Minimal list factory for Java 8 (List.of is Java 9+). */
    private static final class ListUtils {
        private static <T> List<T> of(T... values) {
            return java.util.Arrays.asList(values);
        }
    }
}
