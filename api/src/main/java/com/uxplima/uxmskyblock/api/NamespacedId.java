package com.uxplima.uxmskyblock.api;

import java.util.Objects;

public final class NamespacedId {

    private final String value;

    private NamespacedId(String value) {
        this.value = value;
    }

    public static NamespacedId of(String namespacedString) {
        Objects.requireNonNull(namespacedString, "namespacedString must not be null");
        return new NamespacedId(namespacedString);
    }

    public String asString() {
        return value;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof NamespacedId other)) {
            return false;
        }
        return this.value.equals(other.value);
    }

    @Override
    public int hashCode() {
        return value.hashCode();
    }
}
