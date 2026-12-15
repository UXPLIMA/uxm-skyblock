package com.uxplima.uxmskyblock.core.domain.access;

public enum TerminationPolicy {
    UNTIL_REVOKED,

    UNTIL_SESSION_END,

    NODE_PROCESS_RESTART,

    UNTIL_TIMESTAMP
}
