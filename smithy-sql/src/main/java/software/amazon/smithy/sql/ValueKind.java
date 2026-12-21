/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql;

/**
 * The logical kind of value stored in a SQL column. The kind drives dialect
 * type selection (see {@code SqlDialect}), {@code @smithy.sql#serverDefault}
 * validation, and DDL emission; it is independent of any dialect-specific
 * type override applied with {@code @smithy.sql#column}.
 */
public enum ValueKind {
    /** UUID (PostgreSQL {@code uuid}). */
    UUID,

    /**
     * Text. Maps to {@code varchar(n)} when the target shape's
     * {@code @length} has a fixed min == max, and {@code text} otherwise.
     */
    STRING,

    /** 32-bit integer ({@code byte}, {@code short}, or {@code int}). */
    INTEGER,

    /** 64-bit integer ({@code long}). */
    LONG,

    /** Boolean. */
    BOOLEAN,

    /** Point in time ({@code smithy.api#Timestamp}). */
    TIMESTAMP,

    /**
     * JSON document ({@code smithy.api#Document}, lists, maps, and sets).
     */
    JSON,

    /** Opaque bytes ({@code smithy.api#Blob}). */
    BLOB,

    /** 32-bit floating point. */
    FLOAT,

    /** 64-bit floating point. */
    DOUBLE
}
