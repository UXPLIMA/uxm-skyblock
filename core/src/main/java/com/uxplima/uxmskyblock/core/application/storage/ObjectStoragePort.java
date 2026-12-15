package com.uxplima.uxmskyblock.core.application.storage;

import java.util.List;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.storage.StorageBucket;
import com.uxplima.uxmskyblock.core.domain.storage.StorageObjectMetadata;

public interface ObjectStoragePort {

    void putObject(StorageBucket bucket, String objectKey, byte[] data, StorageObjectMetadata metadata);

    Optional<byte[]> getObject(StorageBucket bucket, String objectKey);

    boolean exists(StorageBucket bucket, String objectKey);

    void deleteObject(StorageBucket bucket, String objectKey);

    List<String> listObjects(StorageBucket bucket, String prefix);

    Optional<StorageObjectMetadata> getMetadata(StorageBucket bucket, String objectKey);

    default void putStream(
            StorageBucket bucket, String objectKey, java.io.InputStream inputStream, StorageObjectMetadata metadata) {
        try {
            putObject(bucket, objectKey, inputStream.readAllBytes(), metadata);
        } catch (java.io.IOException e) {
            throw new RuntimeException("Failed to read input stream for object: " + objectKey, e);
        }
    }

    default Optional<java.io.InputStream> openStream(StorageBucket bucket, String objectKey) {
        return getObject(bucket, objectKey).map(java.io.ByteArrayInputStream::new);
    }

    default java.util.Set<com.uxplima.uxmskyblock.core.domain.storage.ObjectStorageCapability> capabilities() {
        return java.util.Set.of();
    }

    default com.uxplima.uxmskyblock.core.domain.storage.ObjectStorageProviderId providerId() {
        return com.uxplima.uxmskyblock.core.domain.storage.ObjectStorageProviderId.of("generic");
    }

    default void validateRequiredCapabilities(
            java.util.Set<com.uxplima.uxmskyblock.core.domain.storage.ObjectStorageCapability> requiredCapabilities) {
        java.util.Objects.requireNonNull(requiredCapabilities, "requiredCapabilities must not be null");
        java.util.Set<com.uxplima.uxmskyblock.core.domain.storage.ObjectStorageCapability> supported = capabilities();
        java.util.Set<com.uxplima.uxmskyblock.core.domain.storage.ObjectStorageCapability> missing =
                new java.util.HashSet<>(requiredCapabilities);
        missing.removeAll(supported);
        if (!missing.isEmpty()) {
            throw new com.uxplima.uxmskyblock.core.domain.storage.StorageCapabilityMissingException(
                    "Storage provider " + providerId() + " lacks required capabilities: " + missing);
        }
    }
}
