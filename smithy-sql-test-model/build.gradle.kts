/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
plugins {
    id("smithy.module-conventions")
    id("smithy.smithy-format-conventions")
}

description = "Defines the Smithy model corpus used to test the smithy-sql modules."

extra["displayName"] = "Smithy :: SQL :: Test Model"
extra["moduleName"] = "software.amazon.smithy.sql.test.model"

dependencies {
    api(project(":smithy-sql-traits"))
}
