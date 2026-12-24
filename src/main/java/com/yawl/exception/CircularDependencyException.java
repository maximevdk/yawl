package com.yawl.exception;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Thrown when a circular dependency is detected in the bean dependency graph.
 */
public class CircularDependencyException extends RuntimeException {
    private static final String MESSAGE = "Circular dependency detected: %s";

    private CircularDependencyException(String message) {
        super(message);
    }

    /**
     * Creates an exception describing the cycle found in the bean dependency graph.
     *
     * @param cycle the bean types forming the cycle, in dependency order, with the first type repeated at the end
     * @return a new exception instance
     */
    public static CircularDependencyException forCycle(List<Class<?>> cycle) {
        var path = cycle.stream().map(Class::getName).collect(Collectors.joining(" -> "));
        return new CircularDependencyException(MESSAGE.formatted(path));
    }
}
