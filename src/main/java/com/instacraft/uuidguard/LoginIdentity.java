package com.instacraft.uuidguard;

import java.util.Locale;
import java.util.UUID;

public record LoginIdentity(
        String playerName,
        String nameKey,
        UUID presentedUuid,
        UUID canonicalUuid,
        IdentityKind kind,
        UUID floodgateUuid,
        String xuid,
        String source
) {
    public static LoginIdentity javaPlayer(String playerName, UUID presentedUuid) {
        return new LoginIdentity(
                playerName,
                key(playerName),
                presentedUuid,
                presentedUuid,
                IdentityKind.JAVA,
                null,
                null,
                "bukkit"
        );
    }

    public static LoginIdentity bedrockFromFloodgateUuid(String playerName, UUID floodgateUuid) {
        return new LoginIdentity(
                playerName,
                key(playerName),
                floodgateUuid,
                floodgateUuid,
                IdentityKind.BEDROCK,
                floodgateUuid,
                null,
                "floodgate-uuid"
        );
    }

    public static LoginIdentity unresolvedFloodgate(String playerName, UUID presentedUuid) {
        return new LoginIdentity(
                playerName,
                key(playerName),
                presentedUuid,
                presentedUuid,
                IdentityKind.UNKNOWN,
                null,
                null,
                "floodgate-unresolved"
        );
    }

    public boolean isBedrock() {
        return kind.isBedrock();
    }

    public boolean isFloodgateUnresolved() {
        return "floodgate-unresolved".equals(source);
    }

    public static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
