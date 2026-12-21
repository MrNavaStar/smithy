/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql;

import java.util.List;
import java.util.stream.Collectors;
import software.amazon.smithy.model.Model;
import software.amazon.smithy.model.validation.AbstractValidator;
import software.amazon.smithy.model.validation.Severity;
import software.amazon.smithy.model.validation.ValidationEvent;

/**
 * Validates the SQL mapping declared by {@code smithy.sql} traits at model
 * load time, so that unmappable models fail the build instead of surfacing at
 * runtime.
 *
 * <p>Every issue is reported as an ERROR event with the event id
 * {@code SqlSchema}.
 */
public final class SqlModelValidator extends AbstractValidator {
    /** Event id used for every SQL mapping validation event. */
    public static final String EVENT_ID = "SqlSchema";

    @Override
    public List<ValidationEvent> validate(Model model) {
        return SqlSchemaPlanner.issues(model)
                .stream()
                .map(issue -> ValidationEvent.builder()
                        .id(EVENT_ID)
                        .severity(Severity.ERROR)
                        .message(issue.getMessage())
                        .shapeId(issue.getShapeId())
                        .sourceLocation(issue.getSourceLocation())
                        .build())
                .collect(Collectors.toList());
    }
}
