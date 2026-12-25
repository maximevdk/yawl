package com.yawl;

import java.io.IOException;
import java.util.List;

public class MockClassLoader extends ClassLoader {
    private final List<String> hiddenClasses;
    private final List<String> knownClasses;

    public MockClassLoader(List<Class<?>> knownClasses, List<Class<?>> hiddenClasses) {
        this.knownClasses = knownClasses.stream().map(Class::getName).toList();
        this.hiddenClasses = hiddenClasses.stream().map(Class::getName).toList();
    }

    @Override
    public Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        if (hiddenClasses.contains(name)) {
            throw new ClassNotFoundException(name);
        }

        if (!knownClasses.contains(name)) {
            return super.loadClass(name, resolve);
        }

        var loaded = findLoadedClass(name);
        if (loaded != null) {
            return loaded;
        }
        try (var in = getParent().getResourceAsStream(name.replace('.', '/') + ".class")) {
            if (in == null) {
                throw new ClassNotFoundException(name);
            }
            var bytes = in.readAllBytes();
            return defineClass(name, bytes, 0, bytes.length);
        } catch (IOException e) {
            throw new ClassNotFoundException(name, e);
        }
    }
}
