package com.instacraft.uuidguard;

public record IdentityResolution(
        LoginIdentity identity,
        boolean definitive,
        int attempts,
        long elapsedMillis,
        String detail
) {
    public static IdentityResolution definitive(LoginIdentity identity) {
        return new IdentityResolution(identity, true, 1, 0L, identity.source());
    }

    public static IdentityResolution unresolved(LoginIdentity identity, String detail) {
        return new IdentityResolution(identity, false, 1, 0L, detail);
    }

    public IdentityResolution withTiming(int attempts, long elapsedMillis) {
        return new IdentityResolution(identity, definitive, attempts, elapsedMillis, detail);
    }

    public boolean resolvedAfterWait() {
        return definitive && attempts > 1;
    }
}
