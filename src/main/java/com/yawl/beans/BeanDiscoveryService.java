package com.yawl.beans;

import com.yawl.annotations.Bean;
import com.yawl.annotations.Conditional;
import com.yawl.annotations.ConditionalOnClass;
import com.yawl.annotations.ConditionalOnClassName;
import com.yawl.annotations.Configuration;
import com.yawl.annotations.Discoverable;
import com.yawl.annotations.HttpClient;
import com.yawl.annotations.Import;
import com.yawl.beans.model.BeanDefinition;
import com.yawl.common.util.BeanUtil;
import com.yawl.common.util.StringUtils;
import com.yawl.configuration.Environment;
import io.github.classgraph.AnnotationInfo;
import io.github.classgraph.ClassGraph;
import io.github.classgraph.ClassInfo;
import io.github.classgraph.MethodInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static java.util.function.Predicate.not;

/**
 * Scans the classpath to discover bean definitions from {@link Configuration} classes,
 * {@link Discoverable}-annotated components, and {@link HttpClient}-annotated interfaces.
 */
public class BeanDiscoveryService {
    private static final Logger log = LoggerFactory.getLogger(BeanDiscoveryService.class);

    private final Environment environment;

    public BeanDiscoveryService(Environment environment) {
        this.environment = environment;
    }

    /**
     * Discovers bean definitions declared in the given configuration class and its imports.
     *
     * @param configClass the configuration class to scan
     * @return the set of discovered bean definitions
     */
    public Set<BeanDefinition> discoverFromConfigClass(Class<?> configClass) {
        return discoverFromConfigClass(configClass, new HashSet<>());
    }

    /**
     * Scans the package of the given base class for all {@link Discoverable}-annotated components.
     *
     * @param pkg the package to be used as the scan root
     * @return the set of discovered bean definitions
     */
    public Set<BeanDefinition> discoverAll(Package pkg) {
        try (var result = new ClassGraph().enableAllInfo().acceptPackages(pkg.getName()).scan()) {
            return result.getClassesWithAnnotation(Discoverable.class)
                    .stream()
                    .filter(not(ClassInfo::isAnnotation))
                    .filter(this::hasEnabledCondition)
                    .filter(this::hasEnabledConditionOnPresentClass)
                    .flatMap(this::map)
                    .collect(Collectors.toSet());
        }
    }

    /**
     * Discovers bean definitions from an explicit set of classes.
     *
     * @param classes the classes to inspect
     * @return the set of discovered bean definitions
     */
    public Set<BeanDefinition> discoverSet(Set<Class<?>> classes) {
        var classNames = classes.stream().map(Class::getName).toArray(String[]::new);
        try (var result = new ClassGraph().enableAllInfo().acceptClasses(classNames).scan()) {
            return result.getClassesWithAnnotation(Discoverable.class)
                    .stream()
                    .filter(not(ClassInfo::isAnnotation))
                    .filter(this::hasEnabledCondition)
                    .filter(this::hasEnabledConditionOnPresentClass)
                    .flatMap(this::map)
                    .collect(Collectors.toSet());
        }
    }

    private Set<BeanDefinition> discoverFromConfigClass(Class<?> configClass, Set<Class<?>> visited) {
        if (!configClass.isAnnotationPresent(Configuration.class)) {
            throw new IllegalArgumentException("No config class provided");
        }

        if (!hasEnabledConditionOnPresentClass(configClass.getAnnotation(ConditionalOnClass.class))) {
            log.trace("Ignored config class {} because conditional class not found on classpath", configClass);
            return Set.of();
        }

        if (!hasEnabledConditionOnPresentClass(configClass.getAnnotation(ConditionalOnClassName.class))) {
            log.trace("Ignored config class {} because conditional class not found on classpath", configClass);
            return Set.of();
        }

        if (!hasEnabledCondition(configClass.getAnnotation(Conditional.class))) {
            log.trace("Ignored config class {} because property does not match", configClass);
            return Set.of();
        }

        if (!visited.add(configClass)) {
            return Set.of();
        }

        log.trace("Reading config class {}", configClass);

        var definitions = new HashSet<BeanDefinition>(1);
        definitions.add(new BeanDefinition(BeanUtil.getBeanName(configClass), configClass));

        if (configClass.isAnnotationPresent(Import.class)) {
            for (Class<?> importedClass : configClass.getAnnotation(Import.class).value()) {
                if (importedClass.isAnnotationPresent(Configuration.class)) {
                    definitions.addAll(discoverFromConfigClass(importedClass, visited));
                } else {
                    definitions.addAll(discoverSet(Set.of(importedClass)));
                }
            }
        }

        Stream.of(configClass.getDeclaredMethods())
                .filter(method -> method.isAnnotationPresent(Bean.class))
                .filter(this::hasEnabledCondition)
                .filter(this::hasEnabledConditionOnPresentClass)
                .map(this::map)
                .forEach(definitions::add);

        return definitions;
    }

    private Stream<BeanDefinition> map(ClassInfo info) {
        if (info.hasAnnotation(Configuration.class)) {
            var methods = info.getDeclaredMethodInfo().stream()
                    .filter(methodInfo -> methodInfo.hasAnnotation(Bean.class))
                    .filter(this::hasEnabledCondition)
                    .filter(this::hasEnabledConditionOnPresentClass)
                    .map(MethodInfo::loadClassAndGetMethod)
                    .map(this::map);
            var configuration = info.getDeclaredConstructorInfo().stream()
                    .filter(MethodInfo::isConstructor)
                    .max(Comparator.comparingInt(m -> m.getParameterInfo().length))
                    .stream()
                    .map(MethodInfo::loadClassAndGetConstructor)
                    .map(this::map);
            return Stream.concat(methods, configuration);
        }

        if (info.hasAnnotation(HttpClient.class)) {
            var clazz = info.loadClass();
            return Stream.of(new BeanDefinition(BeanUtil.getBeanName(clazz), clazz));
        }

        return info.getDeclaredConstructorInfo().stream()
                .filter(MethodInfo::isConstructor)
                .max(Comparator.comparingInt(m -> m.getParameterInfo().length))
                .stream()
                .map(MethodInfo::loadClassAndGetConstructor)
                .map(this::map);
    }

    private BeanDefinition map(Method method) {
        var bean = method.getAnnotation(Bean.class);
        var name = StringUtils.hasText(bean.name()) ? bean.name() : method.getName();
        var dependencies = Arrays.stream(method.getParameters()).map(this::map).toList();
        return new BeanDefinition(name, method.getReturnType(), dependencies, method);
    }

    private BeanDefinition map(Constructor<?> constructor) {
        var clazz = constructor.getDeclaringClass();
        var dependencies = Arrays.stream(constructor.getParameters()).map(this::map).toList();
        return new BeanDefinition(BeanUtil.getBeanName(clazz), clazz, dependencies, null);
    }

    private BeanDefinition map(Parameter parameter) {
        var name = BeanUtil.getParameterName(parameter);
        return new BeanDefinition(name, parameter.getType());
    }

    private boolean hasEnabledCondition(MethodInfo info) {
        var conditional = (Conditional) Optional.ofNullable(info.getAnnotationInfo(Conditional.class))
                .map(AnnotationInfo::loadClassAndInstantiate)
                .orElse(null);

        return hasEnabledCondition(conditional);
    }

    private boolean hasEnabledConditionOnPresentClass(MethodInfo info) {
        var conditionalOnClass = (ConditionalOnClass) Optional.ofNullable(info.getAnnotationInfo(ConditionalOnClass.class))
                .map(AnnotationInfo::loadClassAndInstantiate)
                .orElse(null);
        var conditionalOnClassName = (ConditionalOnClassName) Optional.ofNullable(info.getAnnotationInfo(ConditionalOnClassName.class))
                .map(AnnotationInfo::loadClassAndInstantiate)
                .orElse(null);

        return hasEnabledConditionOnPresentClass(conditionalOnClass) && hasEnabledConditionOnPresentClass(conditionalOnClassName);
    }

    private boolean hasEnabledCondition(Method method) {
        var conditional = method.getAnnotation(Conditional.class);
        return hasEnabledCondition(conditional);
    }

    private boolean hasEnabledConditionOnPresentClass(AnnotatedElement element) {
        var conditionalOnClass = element.getAnnotation(ConditionalOnClass.class);
        var conditionalOnClassName = element.getAnnotation(ConditionalOnClassName.class);

        return hasEnabledConditionOnPresentClass(conditionalOnClass) && hasEnabledConditionOnPresentClass(conditionalOnClassName);
    }

    private boolean hasEnabledCondition(ClassInfo info) {
        var conditional = (Conditional) Optional.ofNullable(info.getAnnotationInfo(Conditional.class))
                .map(AnnotationInfo::loadClassAndInstantiate)
                .orElse(null);
        return hasEnabledCondition(conditional);
    }

    private boolean hasEnabledConditionOnPresentClass(ClassInfo info) {
        var conditionalOnClass = (ConditionalOnClass) Optional.ofNullable(info.getAnnotationInfo(ConditionalOnClass.class))
                .map(AnnotationInfo::loadClassAndInstantiate)
                .orElse(null);
        var conditionalOnClassName = (ConditionalOnClassName) Optional.ofNullable(info.getAnnotationInfo(ConditionalOnClassName.class))
                .map(AnnotationInfo::loadClassAndInstantiate)
                .orElse(null);

        return hasEnabledConditionOnPresentClass(conditionalOnClass)
                && hasEnabledConditionOnPresentClass(conditionalOnClassName);
    }

    private boolean hasEnabledCondition(Conditional conditional) {
        if (conditional == null) {
            return true;
        }

        return environment.containsPropertyWithValue(conditional.property(), conditional.value());
    }

    private boolean hasEnabledConditionOnPresentClass(ConditionalOnClass conditional) {
        if (conditional == null) {
            return true;
        }

        try {
            conditional.value(); // throws if the referenced class is missing
            return true;
        } catch (TypeNotPresentException ex) {
            return false;
        }
    }

    private boolean hasEnabledConditionOnPresentClass(ConditionalOnClassName conditional) {
        if (conditional == null) {
            return true;
        }

        try {
            Class.forName(conditional.value(), false, getClass().getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError ex) {
            //the class do not exist, return false
            return false;
        }
    }
}
