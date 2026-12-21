/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
plugins {
    id("smithy.module-conventions")
}

description = "This module provides the SQL schema planner, validator, and DDL emitter for Smithy models annotated with smithy.sql traits."

extra["displayName"] = "Smithy :: SQL"
extra["moduleName"] = "software.amazon.smithy.sql"

dependencies {
    api(project(":smithy-model"))
    api(project(":smithy-utils"))
    api(project(":smithy-sql-traits"))
    api(project(":smithy-build"))
}
