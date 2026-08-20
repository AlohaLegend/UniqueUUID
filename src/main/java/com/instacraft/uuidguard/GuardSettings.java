package com.instacraft.uuidguard;

public record GuardSettings(
        boolean blockCrossPlatformNameCollisions,
        boolean migrateBedrockOfflineUuidRecords,
        boolean detectBedrockByFloodgateNameWhenOfflineUuid,
        boolean linkedBedrockUsesJavaIdentity,
        boolean rememberAllowedLogins,
        int floodgateResolutionWaitMs,
        int floodgatePollIntervalMs,
        boolean failClosedUnresolvedFloodgate,
        boolean failClosedWithoutCache,
        boolean dryRun,
        String legacyTable,
        String metaTable,
        int connectTimeoutMs,
        int socketTimeoutMs
) {
    public static GuardSettings defaults() {
        return new GuardSettings(
                true,
                true,
                true,
                true,
                true,
                750,
                25,
                true,
                false,
                false,
                "player_uuid_data",
                "uuid_guard_identity_meta",
                5000,
                5000
        );
    }
}
