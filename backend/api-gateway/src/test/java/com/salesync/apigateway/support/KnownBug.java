package com.salesync.apigateway.support;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.junit.jupiter.api.Tag;

/**
 * Marks a test that asserts the CORRECT behaviour and currently fails because of a
 * known defect (see TESTING.md for the bug list). These are excluded from the default
 * build so it stays green; run them with:  mvn test -Pknown-bugs
 * When the bug is fixed, delete the annotation so the test guards against regressions.
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Tag("known-bug")
public @interface KnownBug {
    /** Bug id from TESTING.md, e.g. "BUG-01". */
    String value();
}
