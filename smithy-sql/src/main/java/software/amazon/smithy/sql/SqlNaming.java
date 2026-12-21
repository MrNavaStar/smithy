/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql;

import java.util.regex.Pattern;

/**
 * Naming helpers shared by the planner and the DDL emitter.
 */
public final class SqlNaming {
    /**
     * The pattern for SQL identifiers that Postgres accepts unquoted: ASCII lowercase
     * letters, digits, and underscores, never starting with a digit.
     *
     * <p>Generated queries interpolate table and column names directly into the SQL text,
     * so only identifiers matching this pattern are safe to emit verbatim. The planner
     * rejects explicit {@code table}/{@code column} names outside it, and the DDL emitter
     * quotes anything outside it.
     */
    public static final Pattern UNQUOTED_IDENTIFIER = Pattern.compile("^[a-z_][a-z0-9_]*$");

    private SqlNaming() {}

    /**
     * Converts a Smithy member name to its snake_case column name.
     *
     * <p>An underscore is inserted before an uppercase letter when the
     * preceding character is lowercase or a digit, or when the following
     * character is lowercase and the preceding character is uppercase. The
     * result is lowercased. Examples: {@code userID} becomes {@code user_id},
     * {@code HTTPCode} becomes {@code http_code}, {@code createdAt} becomes
     * {@code created_at}.
     *
     * @param name The member name to convert.
     * @return Returns the snake_case form of the name.
     */
    static String snakeCase(String name) {
        StringBuilder result = new StringBuilder(name.length() + 4);
        for (int i = 0; i < name.length(); i++) {
            char current = name.charAt(i);
            if (Character.isUpperCase(current)) {
                char previous = i > 0 ? name.charAt(i - 1) : 0;
                char next = i + 1 < name.length() ? name.charAt(i + 1) : 0;
                boolean splitBefore = Character.isLowerCase(previous) || Character.isDigit(previous)
                        || (Character.isUpperCase(previous) && Character.isLowerCase(next));
                if (splitBefore && result.length() > 0) {
                    result.append('_');
                }
            }
            result.append(Character.toLowerCase(current));
        }
        return result.toString();
    }
}
