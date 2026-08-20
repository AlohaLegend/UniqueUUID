package com.instacraft.uuidguard;

import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.geysermc.floodgate.api.FloodgateApi;
import org.geysermc.floodgate.api.player.FloodgatePlayer;

public final class FloodgateIdentityResolver {
    private final PluginManager pluginManager;
    private final GuardSettings settings;
    private final Logger logger;
    private volatile boolean warnedAboutFloodgateError;

    public FloodgateIdentityResolver(PluginManager pluginManager, GuardSettings settings, Logger logger) {
        this.pluginManager = pluginManager;
        this.settings = settings;
        this.logger = logger;
    }

    public IdentityResolution resolve(Player player) {
        return resolve(player.getName(), player.getUniqueId());
    }

    public IdentityResolution resolve(String playerName, UUID presentedUuid) {
        return resolveOnce(playerName, presentedUuid);
    }

    public IdentityResolution resolveWithWait(String playerName, UUID presentedUuid) {
        long started = System.nanoTime();
        int attempts = 1;
        IdentityResolution resolution = resolveOnce(playerName, presentedUuid);
        int waitMs = settings.floodgateResolutionWaitMs();
        if (resolution.definitive() || waitMs <= 0) {
            return resolution;
        }

        long deadline = started + TimeUnit.MILLISECONDS.toNanos(waitMs);
        int pollMs = Math.max(1, Math.min(settings.floodgatePollIntervalMs(), waitMs));
        while (!resolution.definitive() && System.nanoTime() < deadline) {
            long remainingNanos = deadline - System.nanoTime();
            long sleepMs = Math.min(pollMs, Math.max(1L, TimeUnit.NANOSECONDS.toMillis(remainingNanos)));
            try {
                Thread.sleep(sleepMs);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                break;
            }
            attempts++;
            resolution = resolveOnce(playerName, presentedUuid);
        }

        long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
        return resolution.withTiming(attempts, elapsedMs);
    }

    private IdentityResolution resolveOnce(String playerName, UUID presentedUuid) {
        if (!floodgatePluginEnabled()) {
            return IdentityResolution.definitive(LoginIdentity.javaPlayer(playerName, presentedUuid));
        }

        FloodgatePlayer floodgatePlayer = resolveFloodgatePlayer(playerName, presentedUuid);
        if (floodgatePlayer == null) {
            if (UuidUtil.isFloodgateId(presentedUuid)) {
                return IdentityResolution.definitive(
                        LoginIdentity.bedrockFromFloodgateUuid(playerName, presentedUuid)
                );
            }
            if (settings.detectBedrockByFloodgateNameWhenOfflineUuid()
                    && presentedUuid.equals(UuidUtil.offlineUuid(playerName))) {
                return IdentityResolution.unresolved(
                        LoginIdentity.unresolvedFloodgate(playerName, presentedUuid),
                        "offline UUID was presented while Floodgate was enabled, but no Floodgate player data was available"
                );
            }
            return IdentityResolution.definitive(LoginIdentity.javaPlayer(playerName, presentedUuid));
        }

        boolean linked = floodgatePlayer.isLinked();
        UUID floodgateUuid = floodgatePlayer.getJavaUniqueId();
        UUID canonicalUuid = linked && settings.linkedBedrockUsesJavaIdentity()
                ? floodgatePlayer.getCorrectUniqueId()
                : floodgateUuid;
        IdentityKind kind = linked && settings.linkedBedrockUsesJavaIdentity()
                ? IdentityKind.LINKED_BEDROCK
                : IdentityKind.BEDROCK;

        return IdentityResolution.definitive(new LoginIdentity(
                playerName,
                LoginIdentity.key(playerName),
                presentedUuid,
                canonicalUuid,
                kind,
                floodgateUuid,
                floodgatePlayer.getXuid(),
                "floodgate-api"
        ));
    }

    public boolean floodgatePluginEnabled() {
        return pluginManager.isPluginEnabled("floodgate");
    }

    public String floodgatePrefix() {
        try {
            if (!floodgatePluginEnabled()) {
                return "(floodgate disabled)";
            }
            return FloodgateApi.getInstance().getPlayerPrefix();
        } catch (Throwable throwable) {
            return "(unavailable)";
        }
    }

    private FloodgatePlayer resolveFloodgatePlayer(String playerName, UUID presentedUuid) {
        try {
            FloodgateApi api = FloodgateApi.getInstance();

            FloodgatePlayer direct = api.getPlayer(presentedUuid);
            if (direct != null) {
                return direct;
            }

            if (!settings.detectBedrockByFloodgateNameWhenOfflineUuid()) {
                return null;
            }

            if (!presentedUuid.equals(UuidUtil.offlineUuid(playerName))) {
                return null;
            }

            String eventName = normalize(playerName);
            for (FloodgatePlayer candidate : api.getPlayers()) {
                if (matches(candidate, eventName)) {
                    return candidate;
                }
            }
        } catch (Throwable throwable) {
            if (!warnedAboutFloodgateError) {
                warnedAboutFloodgateError = true;
                logger.log(Level.WARNING, "UniqueUUID could not query Floodgate API; marking eligible login unresolved.", throwable);
            }
        }

        return null;
    }

    private boolean matches(FloodgatePlayer player, String eventName) {
        String rawUsername = player.getUsername();
        return eventName.equals(normalize(player.getCorrectUsername()))
                || eventName.equals(normalize(player.getJavaUsername()))
                || eventName.equals(normalize(rawUsername))
                || eventName.equals(normalize(rawUsername == null ? null : rawUsername.replace(' ', '_')));
    }

    private static String normalize(String name) {
        return name == null ? "" : name.toLowerCase(Locale.ROOT);
    }
}
