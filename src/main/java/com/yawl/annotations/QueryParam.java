package com.yawl.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Binds a method parameter to a query string parameter from the request URL.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.PARAMETER})
public @interface QueryParam {
    /**
     * The name of the query parameter.
     *
     * @return the query parameter name
     */
    String name() default "";

    /**
     * Whether the query parameter is required.
     *
     * @return {@code true} if required
     */
    boolean required() default true;
}
