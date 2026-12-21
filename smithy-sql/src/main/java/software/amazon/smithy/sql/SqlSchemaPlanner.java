/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import software.amazon.smithy.model.Model;
import software.amazon.smithy.model.node.Node;
import software.amazon.smithy.model.shapes.EnumShape;
import software.amazon.smithy.model.shapes.IntEnumShape;
import software.amazon.smithy.model.shapes.ListShape;
import software.amazon.smithy.model.shapes.MapShape;
import software.amazon.smithy.model.shapes.MemberShape;
import software.amazon.smithy.model.shapes.OperationShape;
import software.amazon.smithy.model.shapes.SetShape;
import software.amazon.smithy.model.shapes.Shape;
import software.amazon.smithy.model.shapes.ShapeId;
import software.amazon.smithy.model.shapes.ShapeType;
import software.amazon.smithy.model.shapes.StructureShape;
import software.amazon.smithy.model.traits.LengthTrait;
import software.amazon.smithy.model.traits.PatternTrait;
import software.amazon.smithy.sql.traits.ColumnTrait;
import software.amazon.smithy.sql.traits.CrudMode;
import software.amazon.smithy.sql.traits.CrudTrait;
import software.amazon.smithy.sql.traits.IndexDefinition;
import software.amazon.smithy.sql.traits.IndexesTrait;
import software.amazon.smithy.sql.traits.MoneyTrait;
import software.amazon.smithy.sql.traits.OnDelete;
import software.amazon.smithy.sql.traits.ReferencesTrait;
import software.amazon.smithy.sql.traits.ServerDefaultTrait;
import software.amazon.smithy.sql.traits.TableTrait;

/**
 * Plans the canonical {@link SqlSchema} projection of a Smithy model: every
 * structure shape with the {@code @smithy.sql#table} trait becomes a table,
 * every operation shape with the {@code @smithy.sql#crud} trait becomes a
 * CRUD operation, and every unmappable decision is collected as a fatal
 * {@link SqlSchemaIssue}.
 *
 * <p>Planning never guesses: a member that cannot be mapped to a column, a
 * foreign key that does not resolve, or a CRUD contract that is not
 * satisfiable all fail the build instead of being silently skipped.
 */
public final class SqlSchemaPlanner {
    private static final ShapeId NONE_ID = ShapeId.from("smithy.api#None");
    private static final ShapeId UNIT_ID = ShapeId.from("smithy.api#Unit");

    /**
     * Heuristic used to detect UUID columns: a string shape whose
     * {@code @pattern} accepts a canonical lowercase UUID is treated as a
     * UUID. {@code @column.sqlType} is the escape hatch for other cases.
     */
    private static final String UUID_SAMPLE = "123e4567-e89b-12d3-a456-426614174000";

    private SqlSchemaPlanner() {}

    /**
     * Plans the SQL schema of the given model.
     *
     * @param model The model to plan.
     * @return Returns the planned schema.
     * @throws SqlSchemaException If the model contains any unmappable
     *     decision; the exception carries every issue that was found.
     */
    public static SqlSchema plan(Model model) {
        PlanningResult result = planInternal(model);
        if (!result.issues.isEmpty()) {
            throw new SqlSchemaException(result.issues);
        }
        return result.schema;
    }

    /**
     * Returns every issue that prevents planning the given model, without
     * building the schema. Used by {@link SqlModelValidator} to turn mapping
     * problems into model validation errors.
     *
     * @param model The model to check.
     * @return Returns the list of issues, empty when the model plans cleanly.
     */
    public static List<SqlSchemaIssue> issues(Model model) {
        return planInternal(model).issues;
    }

    private static PlanningResult planInternal(Model model) {
        List<SqlSchemaIssue> issues = new ArrayList<>();
        validateServerDefaultPlacement(model, issues);
        validateMoneyShapes(model, issues);

        List<StructureShape> tabledShapes = model.shapes()
                .filter(StructureShape.class::isInstance)
                .map(StructureShape.class::cast)
                .filter(shape -> shape.hasTrait(TableTrait.ID))
                .sorted(Comparator.comparing(Shape::getId))
                .collect(Collectors.toList());

        // Pass 1: columns, primary keys, and indexes for every tabled shape.
        Map<String, TablePlan> plansByName = new LinkedHashMap<>();
        List<TablePlan> plans = new ArrayList<>();
        for (StructureShape shape : tabledShapes) {
            TableTrait tableTrait = shape.expectTrait(TableTrait.class);
            // Generated queries interpolate the table name directly into the SQL text, so only
            // identifiers Postgres accepts unquoted are safe. Report the issue and keep planning
            // so the rest of the model still gets checked; any issue fails the plan.
            if (!SqlNaming.UNQUOTED_IDENTIFIER.matcher(tableTrait.getName()).matches()) {
                addIssue(issues,
                        shape,
                        String.format(
                                "Table name `%s` is not a valid SQL identifier: expected %s",
                                tableTrait.getName(),
                                SqlNaming.UNQUOTED_IDENTIFIER.pattern()));
            }
            String key = tableTrait.getName().toLowerCase(Locale.ROOT);
            TablePlan existing = plansByName.get(key);
            if (existing != null) {
                addIssue(issues,
                        shape,
                        String.format(
                                "Table name `%s` is already used by shape `%s`",
                                tableTrait.getName(),
                                existing.shape.getId()));
                continue;
            }
            TablePlan plan = new TablePlan(shape, tableTrait);
            planColumns(model, shape, plan, issues);
            resolvePrimaryKeys(model, shape, tableTrait, plan, issues);
            resolveIndexes(model, shape, tableTrait, plan, issues);
            plansByName.put(key, plan);
            plans.add(plan);
        }

        // Pass 2: foreign keys, which resolve against the planned tables.
        for (TablePlan plan : plans) {
            resolveForeignKeys(model, plan, plansByName, issues);
        }

        // Pass 3: foreign key cycles. Self-references are allowed; longer
        // cycles make the inline constraint ordering of DDL emission
        // unsatisfiable.
        detectForeignKeyCycles(plans, issues);

        // Pass 4: CRUD operations.
        List<SqlCrudOperation> crudOperations = planCrudOperations(model, plansByName, issues);
        crudOperations.sort(Comparator.comparing(operation -> operation.getOperationId().toString()));

        List<SqlTable> tables = plans.stream()
                .sorted(Comparator.comparing(plan -> plan.tableTrait.getName()))
                .map(TablePlan::toTable)
                .collect(Collectors.toList());

        return new PlanningResult(new SqlSchema(tables, crudOperations), issues);
    }

    private static void validateServerDefaultPlacement(Model model, List<SqlSchemaIssue> issues) {
        for (StructureShape shape : model.getStructureShapes()) {
            if (shape.hasTrait(TableTrait.ID)) {
                continue;
            }
            for (MemberShape member : shape.getAllMembers().values()) {
                if (member.hasTrait(ServerDefaultTrait.ID)) {
                    addIssue(issues,
                            member,
                            "The `serverDefault` trait can only be applied to members of shapes with the "
                                    + "`table` trait");
                }
            }
        }
    }

    /**
     * Validates every shape marked with the {@code money} trait: it must
     * declare both convention members, with {@code amount} mapping to
     * integral minor units and {@code currency} to a string. Runs up front so
     * a mis-modeled monetary value fails the build even when no table
     * currently flattens it.
     */
    private static void validateMoneyShapes(Model model, List<SqlSchemaIssue> issues) {
        for (StructureShape shape : model.getStructureShapes()) {
            if (shape.hasTrait(MoneyTrait.ID)) {
                validateMoneyMember(model, shape, "amount", issues);
                validateMoneyMember(model, shape, "currency", issues);
            }
        }
    }

    private static void validateMoneyMember(
            Model model,
            StructureShape owner,
            String memberName,
            List<SqlSchemaIssue> issues
    ) {
        Optional<MemberShape> maybeMember = owner.getMember(memberName);
        if (!maybeMember.isPresent()) {
            addIssue(issues,
                    owner,
                    String.format("A `@money` structure must have a `%s` member", memberName));
            return;
        }
        MemberShape member = maybeMember.get();
        Optional<Shape> maybeTarget = model.getShape(member.getTarget());
        if (!maybeTarget.isPresent()) {
            // Unresolved references are reported by core model validation.
            return;
        }
        Shape target = maybeTarget.get();
        if (target.getId().equals(NONE_ID) || target.getId().equals(UNIT_ID)) {
            return;
        }
        if (target.getType() == ShapeType.STRUCTURE || target.getType() == ShapeType.UNION) {
            addIssue(issues,
                    member,
                    String.format(
                            "Money members `amount` and `currency` must be scalar values, but `%s` targets `%s`",
                            memberName,
                            target.getId()));
            return;
        }
        if (memberName.equals("amount")) {
            if (target.getType() == ShapeType.FLOAT || target.getType() == ShapeType.DOUBLE) {
                addIssue(issues,
                        member,
                        String.format(
                                "Money `amount` must be an integer or long in minor units, but targets `%s`; floats "
                                        + "are not allowed",
                                target.getId()));
                return;
            }
            switch (target.getType()) {
                case BYTE:
                case SHORT:
                case INTEGER:
                case LONG: {
                    return;
                }
                default: {
                    addIssue(issues,
                            member,
                            String.format(
                                    "Money `amount` must be an integer or long in minor units, but targets `%s`",
                                    target.getId()));
                    return;
                }
            }
        } else if (target.getType() != ShapeType.STRING) {
            addIssue(issues,
                    member,
                    String.format(
                            "Money `currency` must be a string, but targets `%s`",
                            target.getId()));
        }
    }

    private static void planColumns(Model model, StructureShape shape, TablePlan plan, List<SqlSchemaIssue> issues) {
        addColumns(model, shape, "", new ArrayDeque<>(), plan, false, issues);

        Map<String, String> owners = new LinkedHashMap<>();
        for (SqlColumn column : plan.columns) {
            String previousOwner = owners.putIfAbsent(column.getName(), column.getMemberName());
            if (previousOwner != null) {
                MemberShape duplicateMember = shape.getMember(column.getMemberName()).orElse(null);
                Shape issueTarget = duplicateMember == null ? shape : duplicateMember;
                addIssue(issues,
                        issueTarget,
                        String.format(
                                "Column name `%s` is used by both member `%s` and member `%s`; column names must be "
                                        + "unique within a table",
                                column.getName(),
                                previousOwner,
                                column.getMemberName()));
            }
        }
    }

    private static void addColumns(
            Model model,
            StructureShape shape,
            String prefix,
            Deque<ShapeId> flattenStack,
            TablePlan plan,
            boolean ownerIsMoney,
            List<SqlSchemaIssue> issues
    ) {
        for (MemberShape member : shape.getAllMembers().values()) {
            addMemberColumn(model, member, prefix, flattenStack, plan, ownerIsMoney, issues);
        }
    }

    private static void addMemberColumn(
            Model model,
            MemberShape member,
            String prefix,
            Deque<ShapeId> flattenStack,
            TablePlan plan,
            boolean ownerIsMoney,
            List<SqlSchemaIssue> issues
    ) {
        // An explicit `@column` name flows into the generated SQL text either as this member's
        // column name or as a flattened prefix, so it must be an identifier Postgres accepts
        // unquoted. Derived names are safe by construction (Smithy member names are already
        // lowercase identifiers, and snakeCase only inserts underscores).
        Optional<ColumnTrait> columnTrait = member.getTrait(ColumnTrait.class);
        if (columnTrait.flatMap(ColumnTrait::getName)
                .filter(name -> !SqlNaming.UNQUOTED_IDENTIFIER.matcher(name).matches())
                .isPresent()) {
            addIssue(issues,
                    member,
                    String.format(
                            "Column name `%s` from the `column` trait on member `%s` is not a valid SQL identifier: expected %s",
                            columnTrait.get().getName().get(),
                            member.getMemberName(),
                            SqlNaming.UNQUOTED_IDENTIFIER.pattern()));
        }

        ShapeId targetId = member.getTarget();
        Optional<Shape> targetShape = model.getShape(targetId);
        if (!targetShape.isPresent()) {
            // Unresolved references are reported by core model validation.
            return;
        }
        Shape target = targetShape.get();
        if (target.getId().equals(NONE_ID) || target.getId().equals(UNIT_ID)) {
            return;
        }
        if (target.hasTrait(TableTrait.ID)) {
            addIssue(issues,
                    member,
                    String.format(
                            "Member `%s` targets tabled shape `%s`; members of a `@table` shape must not target other "
                                    + "tabled shapes (use the `references` trait for foreign keys)",
                            member.getMemberName(),
                            target.getId()));
            return;
        }
        switch (target.getType()) {
            case STRUCTURE: {
                StructureShape targetStructure = (StructureShape) target;
                if (flattenStack.contains(targetStructure.getId())) {
                    addIssue(issues,
                            member,
                            String.format(
                                    "Member `%s` targets structure `%s`, which is already being flattened; recursive "
                                            + "flattening is not supported",
                                    member.getMemberName(),
                                    target.getId()));
                    return;
                }
                String segment = columnSegment(member, prefix);
                flattenStack.push(targetStructure.getId());
                addColumns(model,
                        targetStructure,
                        segment,
                        flattenStack,
                        plan,
                        targetStructure.hasTrait(MoneyTrait.ID),
                        issues);
                flattenStack.pop();
                return;
            }
            case UNION: {
                addIssue(issues,
                        member,
                        String.format(
                                "Member `%s` targets union `%s`, which cannot be mapped to a SQL column",
                                member.getMemberName(),
                                target.getId()));
                return;
            }
            default: {
                SqlColumn column = mapLeafColumn(model, member, target, prefix, ownerIsMoney, issues);
                if (column != null) {
                    plan.columns.add(column);
                }
                return;
            }
        }
    }

    /**
     * Computes the flattened prefix contributed by a member that is about to
     * be flattened: the {@code @column} name override when present, else the
     * snake_case member name, always followed by an underscore.
     */
    private static String columnSegment(MemberShape member, String prefix) {
        Optional<ColumnTrait> columnTrait = member.getTrait(ColumnTrait.class);
        String base = columnTrait.flatMap(ColumnTrait::getName)
                .orElseGet(() -> SqlNaming.snakeCase(member.getMemberName()));
        return prefix + base + "_";
    }

    private static SqlColumn mapLeafColumn(
            Model model,
            MemberShape member,
            Shape target,
            String prefix,
            boolean ownerIsMoney,
            List<SqlSchemaIssue> issues
    ) {
        SqlColumn.Builder builder = SqlColumn.builder()
                .memberName(member.getMemberName())
                .nullable(!member.isRequired());

        Optional<ColumnTrait> columnTrait = member.getTrait(ColumnTrait.class);
        String columnName = columnTrait.flatMap(ColumnTrait::getName)
                .orElseGet(() -> SqlNaming.snakeCase(member.getMemberName()));
        builder.name(prefix + columnName);
        columnTrait.flatMap(ColumnTrait::getSqlType).ifPresent(builder::sqlType);

        switch (target.getType()) {
            case ENUM: {
                builder.kind(ValueKind.STRING);
                builder.enumValues(new ArrayList<>(((EnumShape) target).getEnumValues().values()));
                break;
            }
            case INT_ENUM: {
                builder.kind(ValueKind.INTEGER);
                builder.enumValues(((IntEnumShape) target).getEnumValues()
                        .values()
                        .stream()
                        .map(String::valueOf)
                        .collect(Collectors.toList()));
                break;
            }
            case STRING: {
                if (isUuidPattern(member, target)) {
                    builder.kind(ValueKind.UUID);
                } else {
                    builder.kind(ValueKind.STRING);
                    fixedLength(member, target).ifPresent(builder::varcharLength);
                }
                break;
            }
            case BYTE:
            case SHORT:
            case INTEGER: {
                builder.kind(ValueKind.INTEGER);
                break;
            }
            case LONG: {
                builder.kind(ValueKind.LONG);
                break;
            }
            case FLOAT: {
                builder.kind(ValueKind.FLOAT);
                break;
            }
            case DOUBLE: {
                builder.kind(ValueKind.DOUBLE);
                break;
            }
            case BOOLEAN: {
                builder.kind(ValueKind.BOOLEAN);
                break;
            }
            case BLOB: {
                builder.kind(ValueKind.BLOB);
                break;
            }
            case TIMESTAMP: {
                builder.kind(ValueKind.TIMESTAMP);
                break;
            }
            case DOCUMENT: {
                builder.kind(ValueKind.JSON);
                break;
            }
            case LIST:
            case SET:
            case MAP: {
                Optional<String> collectionIssue = validateCollectionMember(model, member, target);
                if (collectionIssue.isPresent()) {
                    addIssue(issues, member, collectionIssue.get());
                    return null;
                }
                builder.kind(ValueKind.JSON);
                break;
            }
            default: {
                addIssue(issues,
                        member,
                        String.format(
                                "Member `%s` targets `%s`, which has no SQL mapping",
                                member.getMemberName(),
                                target.getId()));
                return null;
            }
        }

        SqlColumn mapped = builder.build();

        // Money convention: amount is integer minor units and currency is a
        // 3-character ISO 4217 code. The member shapes are validated up front
        // by the @money trait check, so the mapping can be applied directly;
        // user-provided @column.sqlType overrides win.
        if (ownerIsMoney) {
            if (member.getMemberName().equals("amount")) {
                builder.kind(ValueKind.LONG);
            } else if (member.getMemberName().equals("currency") && !mapped.getSqlType().isPresent()) {
                builder.sqlType("char(3)");
            }
        }

        SqlColumn finalProbe = builder.build();
        member.getTrait(ServerDefaultTrait.class)
                .ifPresent(trait -> applyServerDefault(builder, trait, finalProbe, issues, member));
        return builder.build();
    }

    private static Optional<String> validateCollectionMember(Model model, MemberShape member, Shape collection) {
        ShapeId elementTarget = null;
        if (collection.getType() == ShapeType.LIST) {
            elementTarget = ((ListShape) collection).getMember().getTarget();
        } else if (collection.getType() == ShapeType.SET) {
            elementTarget = ((SetShape) collection).getMember().getTarget();
        } else if (collection.getType() == ShapeType.MAP) {
            MapShape mapShape = (MapShape) collection;
            Optional<Shape> keyShape = model.getShape(mapShape.getKey().getTarget());
            if (keyShape.isPresent() && keyShape.get().hasTrait(TableTrait.ID)) {
                return Optional.of(String.format(
                        "Member `%s` is a map whose key targets tabled shape `%s`; collections of tabled shapes "
                                + "cannot be mapped to SQL columns",
                        member.getMemberName(),
                        keyShape.get().getId()));
            }
            Optional<Shape> valueShape = model.getShape(mapShape.getValue().getTarget());
            if (valueShape.isPresent()) {
                Shape value = valueShape.get();
                if (value.hasTrait(TableTrait.ID)) {
                    return Optional.of(String.format(
                            "Member `%s` is a map whose value targets tabled shape `%s`; collections of tabled "
                                    + "shapes cannot be mapped to SQL columns",
                            member.getMemberName(),
                            value.getId()));
                }
                if (value.getType() == ShapeType.UNION) {
                    return Optional.of(String.format(
                            "Member `%s` is a map whose value targets union `%s`, which cannot be mapped to a "
                                    + "SQL column",
                            member.getMemberName(),
                            value.getId()));
                }
            }
            return Optional.empty();
        }
        if (elementTarget != null) {
            Optional<Shape> elementShape = model.getShape(elementTarget);
            if (elementShape.isPresent()) {
                Shape element = elementShape.get();
                if (element.hasTrait(TableTrait.ID)) {
                    return Optional.of(String.format(
                            "Member `%s` is a collection whose member targets tabled shape `%s`; collections of "
                                    + "tabled shapes cannot be mapped to SQL columns",
                            member.getMemberName(),
                            element.getId()));
                }
                if (element.getType() == ShapeType.UNION) {
                    return Optional.of(String.format(
                            "Member `%s` is a collection whose member targets union `%s`, which cannot be mapped "
                                    + "to a SQL column",
                            member.getMemberName(),
                            element.getId()));
                }
            }
        }
        return Optional.empty();
    }

    /**
     * Determines whether a string member maps to a UUID column. The trait can
     * live on the member or on the targeted shape; whichever provides a
     * pattern that accepts a canonical UUID wins.
     */
    private static boolean isUuidPattern(MemberShape member, Shape target) {
        Optional<PatternTrait> pattern = member.getTrait(PatternTrait.class);
        if (!pattern.isPresent()) {
            pattern = target.getTrait(PatternTrait.class);
        }
        return pattern.isPresent() && pattern.get().getPattern().matcher(UUID_SAMPLE).matches();
    }

    /**
     * Computes the fixed varchar length for a string member when its
     * {@code @length} has equal min and max. The trait can live on the member
     * or on the targeted shape.
     */
    private static Optional<Long> fixedLength(MemberShape member, Shape target) {
        Optional<LengthTrait> length = member.getTrait(LengthTrait.class);
        if (!length.isPresent()) {
            length = target.getTrait(LengthTrait.class);
        }
        if (!length.isPresent()) {
            return Optional.empty();
        }
        Optional<Long> min = length.get().getMin();
        Optional<Long> max = length.get().getMax();
        if (min.isPresent() && max.isPresent() && min.get().equals(max.get())) {
            return Optional.of(max.get());
        }
        return Optional.empty();
    }

    private static void applyServerDefault(
            SqlColumn.Builder builder,
            ServerDefaultTrait trait,
            SqlColumn mapped,
            List<SqlSchemaIssue> issues,
            MemberShape member
    ) {
        String value = trait.getValue();
        ValueKind kind = mapped.getKind();

        if (ServerDefaultTrait.UUID4.equals(value)) {
            if (kind != ValueKind.UUID) {
                addIssue(issues,
                        member,
                        String.format(
                                "Computed default `uuid4` can only be applied to members that map to UUID columns, but "
                                        + "member `%s` maps to `%s`",
                                member.getMemberName(),
                                kind));
            } else {
                builder.computedDefault(value);
            }
            return;
        }
        if (ServerDefaultTrait.NOW.equals(value)) {
            if (kind != ValueKind.TIMESTAMP) {
                addIssue(issues,
                        member,
                        String.format(
                                "Computed default `now` can only be applied to members that map to timestamp columns, "
                                        + "but member `%s` maps to `%s`",
                                member.getMemberName(),
                                kind));
            } else {
                builder.computedDefault(value);
            }
            return;
        }

        switch (kind) {
            case UUID:
                tryParse(() -> UUID.fromString(value),
                        () -> addIssue(issues,
                                member,
                                String.format("Default value `%s` is not a valid UUID", value)),
                        () -> builder.defaultLiteral(value));
                break;
            case INTEGER:
                tryParse(() -> Integer.parseInt(value),
                        () -> addIssue(issues,
                                member,
                                String.format("Default value `%s` is not a valid integer", value)),
                        () -> builder.defaultLiteral(value));
                break;
            case LONG:
                tryParse(() -> Long.parseLong(value),
                        () -> addIssue(issues,
                                member,
                                String.format("Default value `%s` is not a valid 64-bit integer", value)),
                        () -> builder.defaultLiteral(value));
                break;
            case BOOLEAN:
                if (value.equals("true") || value.equals("false")) {
                    builder.defaultLiteral(value);
                } else {
                    addIssue(issues,
                            member,
                            String.format(
                                    "Default value `%s` is not a valid boolean (expected `true` or `false`)",
                                    value));
                }
                break;
            case FLOAT:
            case DOUBLE:
                tryParse(() -> Double.parseDouble(value),
                        () -> addIssue(issues,
                                member,
                                String.format("Default value `%s` is not a valid floating-point number", value)),
                        () -> builder.defaultLiteral(value));
                break;
            case STRING:
                if (!mapped.getEnumValues().isEmpty() && !mapped.getEnumValues().contains(value)) {
                    addIssue(issues,
                            member,
                            String.format(
                                    "Default value `%s` is not one of the enum values: %s",
                                    value,
                                    mapped.getEnumValues()));
                } else {
                    builder.defaultLiteral(value);
                }
                break;
            case TIMESTAMP:
                tryParse(() -> parseTimestamp(value),
                        () -> addIssue(issues,
                                member,
                                String.format("Default value `%s` is not a valid timestamp", value)),
                        () -> builder.defaultLiteral(value));
                break;
            case JSON:
                tryParse(() -> Node.parse(value),
                        () -> addIssue(issues,
                                member,
                                String.format("Default value `%s` is not valid JSON", value)),
                        () -> builder.defaultLiteral(value));
                break;
            case BLOB:
                addIssue(issues,
                        member,
                        String.format(
                                "Default value `%s` is not supported on BLOB columns",
                                value));
                break;
            default:
                builder.defaultLiteral(value);
                break;
        }
    }

    private static Object parseTimestamp(String value) {
        try {
            return OffsetDateTime.parse(value);
        } catch (DateTimeParseException e) {
            return Instant.parse(value);
        }
    }

    private static void tryParse(Runnable parse, Runnable onError, Runnable onSuccess) {
        try {
            parse.run();
            onSuccess.run();
        } catch (RuntimeException e) {
            onError.run();
        }
    }

    private static void resolvePrimaryKeys(
            Model model,
            StructureShape shape,
            TableTrait tableTrait,
            TablePlan plan,
            List<SqlSchemaIssue> issues
    ) {
        for (String pkMemberName : tableTrait.getPrimaryKeys()) {
            Optional<MemberShape> pkMember = shape.getMember(pkMemberName);
            if (!pkMember.isPresent()) {
                addIssue(issues,
                        shape,
                        String.format(
                                "Primary key member `%s` is not a member of shape `%s`",
                                pkMemberName,
                                shape.getId()));
                continue;
            }
            MemberShape member = pkMember.get();
            if (!member.isRequired()) {
                addIssue(issues,
                        member,
                        String.format(
                                "Primary key member `%s` must be @required because primary key columns are NOT NULL",
                                member.getMemberName()));
            }
            Optional<Shape> target = model.getShape(member.getTarget());
            if (target.isPresent() && target.get().getType() == ShapeType.STRUCTURE) {
                addIssue(issues,
                        member,
                        String.format(
                                "Primary key member `%s` expands to multiple columns; primary key members must each map "
                                        + "to exactly one column",
                                member.getMemberName()));
            }
            Optional<SqlColumn> column = plan.columns.stream()
                    .filter(candidate -> candidate.getMemberName().equals(pkMemberName))
                    .findFirst();
            column.ifPresent(candidate -> plan.primaryKeyColumns.add(candidate.getName()));
        }
    }

    private static void resolveForeignKeys(
            Model model,
            TablePlan plan,
            Map<String, TablePlan> plansByName,
            List<SqlSchemaIssue> issues
    ) {
        for (MemberShape member : plan.shape.getAllMembers().values()) {
            Optional<ReferencesTrait> referencesTrait = member.getTrait(ReferencesTrait.class);
            if (!referencesTrait.isPresent()) {
                continue;
            }
            ReferencesTrait references = referencesTrait.get();
            TablePlan referencedPlan = plansByName.get(references.getTable().toLowerCase(Locale.ROOT));
            if (referencedPlan == null) {
                addIssue(issues,
                        member,
                        String.format(
                                "Foreign key references table `%s`, which does not match the table name of any `@table` "
                                        + "shape",
                                references.getTable()));
                continue;
            }
            List<String> referencedPkMembers = referencedPlan.tableTrait.getPrimaryKeys();
            if (referencedPkMembers.size() != 1) {
                addIssue(issues,
                        member,
                        String.format(
                                "Foreign key references table `%s`, which must have a single-column primary key",
                                referencedPlan.tableTrait.getName()));
                continue;
            }
            String referencedMemberName = references.getColumn();
            // v1 foreign keys must target the single primary key member of the
            // referenced shape; composite or non-key foreign keys are errors.
            if (!referencedPkMembers.get(0).equals(referencedMemberName)) {
                addIssue(issues,
                        member,
                        String.format(
                                "Foreign key must reference the primary key member `%s` of shape `%s`, but references "
                                        + "member `%s`",
                                referencedPkMembers.get(0),
                                referencedPlan.shape.getId(),
                                referencedMemberName));
                continue;
            }
            Optional<SqlColumn> sourceColumn = plan.columns.stream()
                    .filter(candidate -> candidate.getMemberName().equals(member.getMemberName()))
                    .findFirst();
            if (!sourceColumn.isPresent()) {
                // Column derivation already reported the problem.
                continue;
            }
            if (references.getOnDelete() == OnDelete.SET_NULL && !sourceColumn.get().isNullable()) {
                addIssue(issues,
                        member,
                        String.format(
                                "Foreign key with `onDelete: setNull` requires a nullable column, but column `%s` is "
                                        + "NOT NULL",
                                sourceColumn.get().getName()));
                continue;
            }
            Optional<SqlColumn> referencedColumn = referencedPlan.columns.stream()
                    .filter(candidate -> candidate.getMemberName().equals(referencedMemberName))
                    .findFirst();
            plan.foreignKeys.add(new SqlForeignKey(
                    sourceColumn.get().getName(),
                    referencedPlan.tableTrait.getName(),
                    referencedColumn.map(SqlColumn::getName).orElse(referencedMemberName),
                    references.getOnDelete()));
        }
    }

    private static void detectForeignKeyCycles(List<TablePlan> plans, List<SqlSchemaIssue> issues) {
        Map<String, TablePlan> plansByName = new LinkedHashMap<>();
        for (TablePlan plan : plans) {
            plansByName.put(plan.tableTrait.getName().toLowerCase(Locale.ROOT), plan);
        }
        Set<String> visited = new HashSet<>();
        Deque<String> stack = new ArrayDeque<>();
        Set<String> onStack = new HashSet<>();
        for (TablePlan plan : plans) {
            String key = plan.tableTrait.getName().toLowerCase(Locale.ROOT);
            if (visited.add(key)) {
                visitCycle(plan, plansByName, visited, stack, onStack, issues);
            }
        }
    }

    private static void visitCycle(
            TablePlan plan,
            Map<String, TablePlan> plansByName,
            Set<String> visited,
            Deque<String> stack,
            Set<String> onStack,
            List<SqlSchemaIssue> issues
    ) {
        String key = plan.tableTrait.getName().toLowerCase(Locale.ROOT);
        stack.push(key);
        onStack.add(key);
        for (SqlForeignKey foreignKey : plan.foreignKeys) {
            String targetKey = foreignKey.getTable().toLowerCase(Locale.ROOT);
            if (targetKey.equals(key)) {
                continue; // Self-references are allowed.
            }
            TablePlan target = plansByName.get(targetKey);
            if (target == null) {
                continue;
            }
            if (onStack.contains(targetKey)) {
                List<String> cycle = new ArrayList<>();
                for (Iterator<String> iterator = stack.iterator(); iterator.hasNext();) {
                    String entry = iterator.next();
                    cycle.add(0, entry);
                    if (entry.equals(targetKey)) {
                        break;
                    }
                }
                cycle.add(targetKey);
                addIssue(issues,
                        plan.shape,
                        String.format("Foreign key cycle detected: %s", String.join(" -> ", cycle)));
            } else if (!visited.contains(targetKey)) {
                visited.add(targetKey);
                visitCycle(target, plansByName, visited, stack, onStack, issues);
            }
        }
        stack.pop();
        onStack.remove(key);
    }

    private static void resolveIndexes(
            Model model,
            StructureShape shape,
            TableTrait tableTrait,
            TablePlan plan,
            List<SqlSchemaIssue> issues
    ) {
        Optional<IndexesTrait> indexesTrait = shape.getTrait(IndexesTrait.class);
        if (!indexesTrait.isPresent()) {
            return;
        }
        Set<String> indexNames = new HashSet<>();
        for (IndexDefinition entry : indexesTrait.get().getEntries()) {
            List<String> columnNames = new ArrayList<>();
            boolean valid = true;
            for (String memberName : entry.getColumns()) {
                Optional<MemberShape> member = shape.getMember(memberName);
                if (!member.isPresent()) {
                    addIssue(issues,
                            shape,
                            String.format(
                                    "Index column member `%s` is not a member of shape `%s`",
                                    memberName,
                                    shape.getId()));
                    valid = false;
                    break;
                }
                Optional<Shape> target = model.getShape(member.get().getTarget());
                if (target.isPresent() && target.get().getType() == ShapeType.STRUCTURE) {
                    addIssue(issues,
                            member.get(),
                            String.format(
                                    "Index column member `%s` expands to multiple columns; index columns must each map to "
                                            + "exactly one column",
                                    memberName));
                    valid = false;
                    break;
                }
                Optional<SqlColumn> column = plan.columns.stream()
                        .filter(candidate -> candidate.getMemberName().equals(memberName))
                        .findFirst();
                if (!column.isPresent()) {
                    valid = false;
                    break;
                }
                columnNames.add(column.get().getName());
            }
            if (!valid) {
                continue;
            }
            String indexName = entry.getName()
                    .orElseGet(() -> tableTrait.getName() + "_" + String.join("_", columnNames) + "_idx");
            if (!indexNames.add(indexName)) {
                addIssue(issues,
                        shape,
                        String.format(
                                "Duplicate index name `%s` on shape `%s`",
                                indexName,
                                shape.getId()));
                continue;
            }
            plan.indexes.add(new SqlIndex(indexName, columnNames, entry.isUnique()));
        }
    }

    private static List<SqlCrudOperation> planCrudOperations(
            Model model,
            Map<String, TablePlan> plansByName,
            List<SqlSchemaIssue> issues
    ) {
        List<SqlCrudOperation> operations = new ArrayList<>();
        for (OperationShape operation : model.getOperationShapes()) {
            Optional<CrudTrait> crudTrait = operation.getTrait(CrudTrait.class);
            if (!crudTrait.isPresent()) {
                continue;
            }
            CrudTrait crud = crudTrait.get();
            Optional<Shape> outputShape = model.getShape(operation.getOutputShape());
            if (!outputShape.isPresent() || !outputShape.get().hasTrait(TableTrait.ID)) {
                addIssue(issues,
                        operation,
                        String.format(
                                "The output shape `%s` of operation `%s` must have the `table` trait",
                                operation.getOutputShape(),
                                operation.getId()));
                continue;
            }
            StructureShape outputStructure = (StructureShape) outputShape.get();
            TableTrait outputTable = outputStructure.expectTrait(TableTrait.class);
            if (!crud.getName().equals(outputTable.getName())) {
                addIssue(issues,
                        operation,
                        String.format(
                                "The `crud` trait names table `%s`, but the output shape's `table` trait names table "
                                        + "`%s`",
                                crud.getName(),
                                outputTable.getName()));
                continue;
            }
            TablePlan tablePlan = plansByName.get(outputTable.getName().toLowerCase(Locale.ROOT));
            if (tablePlan == null) {
                continue; // Duplicate table names already reported.
            }

            if (operation.getInputShape().equals(UNIT_ID)) {
                addIssue(issues,
                        operation,
                        String.format(
                                "Operation `%s` has no input shape; CRUD operations must have an input shape",
                                operation.getId()));
                continue;
            }
            Optional<Shape> inputShape = model.getShape(operation.getInputShape());
            if (!inputShape.isPresent() || inputShape.get().getType() != ShapeType.STRUCTURE) {
                addIssue(issues,
                        operation,
                        String.format(
                                "The input shape `%s` of operation `%s` must be a structure",
                                operation.getInputShape(),
                                operation.getId()));
                continue;
            }
            StructureShape inputStructure = (StructureShape) inputShape.get();
            Set<String> inputMemberNames = inputStructure.getAllMembers().keySet();
            StructureShape tableStructure = tablePlan.shape;

            for (MemberShape inputMember : inputStructure.getAllMembers().values()) {
                if (!tableStructure.getAllMembers().containsKey(inputMember.getMemberName())) {
                    addIssue(issues,
                            operation,
                            String.format(
                                    "Input member `%s` of operation `%s` does not correspond to a member of tabled "
                                            + "shape `%s`",
                                    inputMember.getMemberName(),
                                    operation.getId(),
                                    tableStructure.getId()));
                }
            }

            CrudMode mode = crud.getMode();
            List<String> pkMembers = outputTable.getPrimaryKeys();
            if (mode == CrudMode.GET || mode == CrudMode.UPDATE || mode == CrudMode.UPSERT) {
                for (String pkMember : pkMembers) {
                    if (!inputMemberNames.contains(pkMember)) {
                        addIssue(issues,
                                operation,
                                String.format(
                                        "CRUD mode `%s` requires the input of operation `%s` to cover the primary key "
                                                + "member `%s`",
                                        mode.getValue(),
                                        operation.getId(),
                                        pkMember));
                    }
                }
            }
            if (mode == CrudMode.UPDATE) {
                for (MemberShape inputMember : inputStructure.getAllMembers().values()) {
                    if (pkMembers.contains(inputMember.getMemberName())) {
                        continue;
                    }
                    if (inputMember.isRequired()) {
                        addIssue(issues,
                                operation,
                                String.format(
                                        "CRUD mode `update` can only patch optional members, but input member `%s` of "
                                                + "operation `%s` is @required",
                                        inputMember.getMemberName(),
                                        operation.getId()));
                    }
                }
            }
            if (mode == CrudMode.CREATE || mode == CrudMode.UPSERT) {
                for (MemberShape tableMember : tableStructure.getAllMembers().values()) {
                    if (tableMember.isRequired()
                            && !inputMemberNames.contains(tableMember.getMemberName())
                            && !tableMember.hasTrait(ServerDefaultTrait.ID)) {
                        addIssue(issues,
                                operation,
                                String.format(
                                        "CRUD mode `%s` requires required table member `%s` to be present in the input "
                                                + "of operation `%s` or have a `serverDefault`",
                                        mode.getValue(),
                                        tableMember.getMemberName(),
                                        operation.getId()));
                    }
                }
            }
            operations.add(new SqlCrudOperation(operation.getId(), crud.getName(), mode));
        }
        return operations;
    }

    private static void addIssue(List<SqlSchemaIssue> issues, Shape shape, String message) {
        issues.add(new SqlSchemaIssue(shape.getId(), message, shape.getSourceLocation()));
    }

    private static final class PlanningResult {
        private final SqlSchema schema;
        private final List<SqlSchemaIssue> issues;

        private PlanningResult(SqlSchema schema, List<SqlSchemaIssue> issues) {
            this.schema = schema;
            this.issues = issues;
        }
    }

    /**
     * Mutable per-table planning state, converted to a {@link SqlTable} once
     * all passes complete.
     */
    private static final class TablePlan {
        private final StructureShape shape;
        private final TableTrait tableTrait;
        private final List<SqlColumn> columns = new ArrayList<>();
        private final List<String> primaryKeyColumns = new ArrayList<>();
        private final List<SqlForeignKey> foreignKeys = new ArrayList<>();
        private final List<SqlIndex> indexes = new ArrayList<>();

        private TablePlan(StructureShape shape, TableTrait tableTrait) {
            this.shape = shape;
            this.tableTrait = tableTrait;
        }

        private SqlTable toTable() {
            return SqlTable.builder()
                    .shapeId(shape.getId())
                    .name(tableTrait.getName())
                    .schema(tableTrait.getSchema().orElse(null))
                    .primaryKeys(primaryKeyColumns)
                    .columns(columns)
                    .foreignKeys(foreignKeys)
                    .indexes(indexes)
                    .build();
        }
    }
}
