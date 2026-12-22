/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import software.amazon.smithy.model.node.Node;
import software.amazon.smithy.model.node.ObjectNode;
import software.amazon.smithy.model.node.ToNode;

/**
 * A single column of a {@link SqlTable}, projected from a member of a
 * tabled Smithy structure.
 */
public final class SqlColumn implements ToNode {
    private final String memberName;
    private final String name;
    private final ValueKind kind;
    private final boolean nullable;
    private final Optional<String> sqlType;
    private final Optional<Long> varcharLength;
    private final List<String> enumValues;
    private final Optional<String> defaultLiteral;
    private final Optional<String> computedDefault;

    SqlColumn(Builder builder) {
        this.memberName = Objects.requireNonNull(builder.memberName);
        this.name = Objects.requireNonNull(builder.name);
        this.kind = Objects.requireNonNull(builder.kind);
        this.nullable = builder.nullable;
        this.sqlType = Optional.ofNullable(builder.sqlType);
        this.varcharLength = Optional.ofNullable(builder.varcharLength);
        this.enumValues = builder.enumValues == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(builder.enumValues);
        this.defaultLiteral = Optional.ofNullable(builder.defaultLiteral);
        this.computedDefault = Optional.ofNullable(builder.computedDefault);
    }

    /**
     * @return Returns a builder used to create {@link SqlColumn}.
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * @return Returns the name of the Smithy member this column was projected
     *     from.
     */
    public String getMemberName() {
        return memberName;
    }

    /**
     * @return Returns the name of the column.
     */
    public String getName() {
        return name;
    }

    /**
     * @return Returns the logical kind of the column.
     */
    public ValueKind getKind() {
        return kind;
    }

    /**
     * @return Returns whether the column is nullable (the member is not
     *     {@code @required}).
     */
    public boolean isNullable() {
        return nullable;
    }

    /**
     * @return Returns the dialect-specific type override from
     *     {@code @smithy.sql#column}, if set. When present, DDL generators
     *     emit this type instead of the type derived from {@link #getKind()}.
     */
    public Optional<String> getSqlType() {
        return sqlType;
    }

    /**
     * @return Returns the fixed character length of a {@link ValueKind#STRING}
     *     column when the target shape's {@code @length} has min == max,
     *     which maps to {@code varchar(n)} in dialects that support it.
     */
    public Optional<Long> getVarcharLength() {
        return varcharLength;
    }

    /**
     * @return Returns the wire values of the enum that constrains this column,
     *     when the member targets an enum shape. DDL generators emit a CHECK
     *     constraint from these values.
     */
    public List<String> getEnumValues() {
        return enumValues;
    }

    /**
     * @return Returns the literal {@code @smithy.sql#serverDefault} value, if
     *     set. Computed defaults ({@code uuid4}, {@code now}) are reported
     *     separately via {@link #getComputedDefault()}.
     */
    public Optional<String> getDefaultLiteral() {
        return defaultLiteral;
    }

    /**
     * @return Returns the computed {@code @smithy.sql#serverDefault} value
     *     ({@code uuid4} or {@code now}), if set. DDL emission renders a
     *     dialect-specific {@code DEFAULT} expression so the database, not
     *     generated code, fills the value on insert.
     */
    public Optional<String> getComputedDefault() {
        return computedDefault;
    }

    @Override
    public Node toNode() {
        ObjectNode.Builder builder = Node.objectNodeBuilder()
                .withMember("member", memberName)
                .withMember("name", name)
                .withMember("kind", kind.name())
                .withMember("nullable", nullable);
        sqlType.ifPresent(value -> builder.withMember("sqlType", value));
        varcharLength.ifPresent(value -> builder.withMember("length", value));
        if (!enumValues.isEmpty()) {
            builder.withMember("enumValues", Node.fromStrings(enumValues));
        }
        defaultLiteral.ifPresent(value -> builder.withMember("default", value));
        computedDefault.ifPresent(value -> builder.withMember("computedDefault", value));
        return builder.build();
    }

    /**
     * Builder for creating a {@code SqlColumn}.
     */
    public static final class Builder implements software.amazon.smithy.utils.SmithyBuilder<SqlColumn> {
        private String memberName;
        private String name;
        private ValueKind kind;
        private boolean nullable;
        private String sqlType;
        private Long varcharLength;
        private List<String> enumValues;
        private String defaultLiteral;
        private String computedDefault;

        private Builder() {}

        @Override
        public SqlColumn build() {
            return new SqlColumn(this);
        }

        public Builder memberName(String memberName) {
            this.memberName = memberName;
            return this;
        }

        public Builder name(String name) {
            this.name = name;
            return this;
        }

        public Builder kind(ValueKind kind) {
            this.kind = kind;
            return this;
        }

        public Builder nullable(boolean nullable) {
            this.nullable = nullable;
            return this;
        }

        public Builder sqlType(String sqlType) {
            this.sqlType = sqlType;
            return this;
        }

        public Builder varcharLength(Long varcharLength) {
            this.varcharLength = varcharLength;
            return this;
        }

        public Builder enumValues(List<String> enumValues) {
            this.enumValues = enumValues;
            return this;
        }

        public Builder defaultLiteral(String defaultLiteral) {
            this.defaultLiteral = defaultLiteral;
            return this;
        }

        public Builder computedDefault(String computedDefault) {
            this.computedDefault = computedDefault;
            return this;
        }
    }
}
