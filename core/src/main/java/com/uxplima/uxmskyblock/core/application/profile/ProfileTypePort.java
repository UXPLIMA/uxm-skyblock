package com.uxplima.uxmskyblock.core.application.profile;

import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.profile.ProfileType;

public interface ProfileTypePort {

    ProfileType typeOf(ProfileId profileId);
}
