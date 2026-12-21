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
 * The {@code ON DELETE} behaviors supported by the {@code smithy.sql#references}
 * trait.
 */
public enum OnDelete {
    /** Prevent deletion of a referenced row that is still referenced. */
    RESTRICT("restrict"),

    /** Delete referencing rows when the referenced row is deleted. */
    CASCADE("cascade"),

    /** Set the referencing column to null when the referenced row is deleted. */
    SET_NULL("setNull");

    private final String value;

    OnDelete(String value) {
        this.value = value;
    }

    /**
     * @return Returns the wire value of the behavior (e.g., {@code "restrict"}).
     */
    public String getValue() {
        return value;
    }

    /**
     * Creates an {@code OnDelete} from its wire value.
     *
     * @param value The wire value of the behavior.
     * @return Returns the matching behavior.
     * @throws SourceException If the value does not match any behavior.
     */
    public static OnDelete fromValue(String value) {
        Optional<OnDelete> match = Arrays.stream(values())
                .filter(behavior -> behavior.value.equals(value))
                .findFirst();
        return match.orElseThrow(() -> new SourceException("Invalid smithy.sql#references onDelete value: `"
                + value + "` is not one of restrict, cascade, or setNull", SourceLocation.NONE));
    }

    @Override
    public String toString() {
        return value;
    }
}
