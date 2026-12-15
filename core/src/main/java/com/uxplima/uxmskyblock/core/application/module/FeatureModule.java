package com.uxplima.uxmskyblock.core.application.module;

import com.uxplima.uxmskyblock.core.domain.module.ModuleDescriptor;
import com.uxplima.uxmskyblock.core.domain.module.ModuleState;

public interface FeatureModule {

    ModuleDescriptor descriptor();

    void enable(ModuleContext context);

    void disable();

    ModuleState state();
}
