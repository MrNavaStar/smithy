/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */
package software.amazon.smithy.sql;

import java.nio.file.Path;
import java.nio.file.Paths;
import software.amazon.smithy.model.Model;

/**
 * Shared test utilities for loading the {@code smithy-sql-test-model} corpus.
 */
public final class TestModels {
    private static final Path TEST_MODEL = Paths.get("..", "smithy-sql-test-model", "model", "bistro.smithy");

    private TestModels() {}

    /**
     * Loads the bistro test corpus with traits and validators discovered from
     * the test classpath.
     *
     * @return Returns the assembled model.
     */
    public static Model bistroModel() {
        Path modelPath = TEST_MODEL;
        if (!java.nio.file.Files.isReadable(modelPath)) {
            throw new IllegalStateException("Unable to read test model at " + modelPath.toAbsolutePath()
                    + " (test working directory: " + System.getProperty("user.dir") + ")");
        }
        return Model.assembler(TestModels.class.getClassLoader())
                .discoverModels(TestModels.class.getClassLoader())
                .addImport(modelPath)
                .assemble()
                .unwrap();
    }
}
