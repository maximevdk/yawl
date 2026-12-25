package com.yawl.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Only loads the annotated component, configuration class or bean method when the class with the given
 * fully qualified name is on the classpath. Use this when the class is not available at compile time.
 *
 * @see ConditionalOnClass
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
public @interface ConditionalOnClassName {
    String value();
}
