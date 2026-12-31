package io.github.aerdionmus.linesim;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class JavaRuntimeBaselineTest {

    @Test
    void runtimeMustBeJava21OrNewer() {

        int javaVersion = Runtime.version().feature();

        assertTrue(
                javaVersion >= 21,
                "LineSim requires Java 21 or newer. Detected Java "
                        + javaVersion
        );
    }
}
