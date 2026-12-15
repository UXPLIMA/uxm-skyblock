package com.uxplima.uxmskyblock.core.application.module;

import java.util.Optional;

public interface ModuleContext {

    String runtimeApiVersion();

    <T> void registerService(Class<T> serviceClass, T instance);

    <T> Optional<T> findService(Class<T> serviceClass);
}
