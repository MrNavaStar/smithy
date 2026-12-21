/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
plugins {
    id("smithy.module-conventions")
    id("smithy.smithy-format-conventions")
}

description = "This module provides Smithy traits that declare relational persistence mappings in a model."

extra["displayName"] = "Smithy :: SQL Traits"
extra["moduleName"] = "software.amazon.smithy.sql.traits"

dependencies {
    api(project(":smithy-model"))
}
