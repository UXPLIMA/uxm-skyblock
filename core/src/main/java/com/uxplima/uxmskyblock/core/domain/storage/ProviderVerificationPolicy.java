package com.uxplima.uxmskyblock.core.domain.storage;

import java.util.Objects;

public final class ProviderVerificationPolicy {

    private ProviderVerificationPolicy() {}

    public static ProviderVerificationStatus promote(
            S3ProviderTarget target, boolean emulatorRunPassed, boolean realProviderSuitePassed) {
        Objects.requireNonNull(target, "target must not be null");

        if (realProviderSuitePassed) {
            return ProviderVerificationStatus.COMPLIANCE_VERIFIED;
        }

        if (emulatorRunPassed) {
            return ProviderVerificationStatus.EMULATOR_VERIFIED;
        }

        return ProviderVerificationStatus.UNVERIFIED;
    }

    public static void validateVerificationStatus(S3StorageConfiguration config) {
        Objects.requireNonNull(config, "config must not be null");

        if (!config.strictVerificationRequired()) {
            return;
        }

        ProviderVerificationStatus status = config.verificationStatus();
        S3ProviderTarget target = config.providerTarget();

        if (target == S3ProviderTarget.AWS_S3 || target == S3ProviderTarget.CLOUDFLARE_R2) {
            if (status != ProviderVerificationStatus.COMPLIANCE_VERIFIED) {
                throw new StorageProviderUnverifiedException("Provider target " + target
                        + " requires COMPLIANCE_VERIFIED status under strict verification mode, but current status is "
                        + status);
            }
        } else {
            if (status == ProviderVerificationStatus.UNVERIFIED) {
                throw new StorageProviderUnverifiedException("Provider target " + target
                        + " requires at least EMULATOR_VERIFIED status under strict verification mode, but current status is "
                        + status);
            }
        }
    }
}
