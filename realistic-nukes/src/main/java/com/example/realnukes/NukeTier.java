package com.example.realnukes;

/** Gameplay-scaled bomb classes. Radius is in blocks (before config scaling). */
public enum NukeTier {
    TACTICAL("tactical", 28, 0.8F),
    STANDARD("standard", 56, 1.0F),
    STRATEGIC("strategic", 96, 1.3F);

    public final String id;
    public final int radius;
    public final float fallout;

    NukeTier(String id, int radius, float fallout) {
        this.id = id;
        this.radius = radius;
        this.fallout = fallout;
    }

    public int effectiveRadius() {
        int scaled = Math.round(radius * NukeConfig.RADIUS_MULTIPLIER.get().floatValue());
        return Math.min(NukeConfig.MAX_RADIUS.get(), Math.max(4, scaled));
    }

    public static NukeTier byOrdinal(int i) {
        NukeTier[] v = values();
        return v[Math.floorMod(i, v.length)];
    }
}
