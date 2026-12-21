/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql.traits;

import java.util.Arrays;
import java.util.Optional;
import software.amazon.smithy.model.SourceException;
import software.amazon.smithy.model.SourceLocation;

/**
 * The CRUD modes supported by the {@code smithy.sql#crud} trait. Each mode
 * defines a contract that every conforming code generator must implement
 * identically; see the trait documentation in
 * {@code smithy.sql.persistence.smithy} for the full contract.
 */
public enum CrudMode {
    /** Insert a new row. */
    CREATE("create"),

    /** Look up a single row by primary key. */
    GET("get"),

    /** Patch the optional members of an existing row. */
    UPDATE("update"),

    /** Insert a new row or patch an existing one. */
    UPSERT("upsert");

    private final String value;

    CrudMode(String value) {
        this.value = value;
    }

    /**
     * @return Returns the wire value of the mode (e.g., {@code "create"}).
     */
    public String getValue() {
        return value;
    }

    /**
     * Creates a {@code CrudMode} from its wire value.
     *
     * @param value The wire value of the mode.
     * @return Returns the matching mode.
     * @throws SourceException If the value does not match any mode.
     */
    public static CrudMode fromValue(String value) {
        Optional<CrudMode> match = Arrays.stream(values())
                .filter(mode -> mode.value.equals(value))
                .findFirst();
        return match.orElseThrow(() -> new SourceException("Invalid smithy.sql#crud mode: `" + value
                + "` is not one of create, get, update, or upsert", SourceLocation.NONE));
    }

    @Override
    public String toString() {
        return value;
    }
}
