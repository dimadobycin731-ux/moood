package com.example.realnukes;

import net.minecraftforge.common.ForgeConfigSpec;

/** Common config: config/realnukes-common.toml (server-side values are what matters in multiplayer). */
public final class NukeConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.BooleanValue BLOCK_DAMAGE;
    public static final ForgeConfigSpec.BooleanValue ENTITY_DAMAGE;
    public static final ForgeConfigSpec.BooleanValue FIRE_ENABLED;
    public static final ForgeConfigSpec.BooleanValue BLINDNESS;
    public static final ForgeConfigSpec.BooleanValue RADIATION_ENABLED;
    public static final ForgeConfigSpec.DoubleValue RADIUS_MULTIPLIER;
    public static final ForgeConfigSpec.IntValue MAX_RADIUS;
    public static final ForgeConfigSpec.IntValue TICK_BUDGET_MS;
    public static final ForgeConfigSpec.IntValue RADIATION_MINUTES;
    public static final ForgeConfigSpec.DoubleValue PARTICLE_DENSITY;
    public static final ForgeConfigSpec.IntValue REDSTONE_FUSE_TICKS;
    public static final ForgeConfigSpec.IntValue REMOTE_FUSE_TICKS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.push("blast");
        BLOCK_DAMAGE = b.comment("Blast destroys blocks (false = only effects and entity damage)")
                .define("blockDamage", true);
        ENTITY_DAMAGE = b.comment("Thermal pulse and shockwave hurt entities")
                .define("entityDamage", true);
        FIRE_ENABLED = b.comment("Thermal pulse ignites the surface within ~1.5x blast radius")
                .define("fire", true);
        BLINDNESS = b.comment("Players who can see the flash get flash-blindness")
                .define("flashBlindness", true);
        RADIUS_MULTIPLIER = b.comment("Scales the blast radius of every bomb tier")
                .defineInRange("radiusMultiplier", 1.0D, 0.1D, 3.0D);
        MAX_RADIUS = b.comment("Hard cap for the blast radius in blocks")
                .defineInRange("maxRadius", 192, 8, 400);
        TICK_BUDGET_MS = b.comment("Milliseconds per server tick spent on destroying blocks. Higher = faster blast but laggier server")
                .defineInRange("tickBudgetMs", 12, 1, 45);
        b.pop();

        b.push("radiation");
        RADIATION_ENABLED = b.comment("Leave a radioactive fallout plume after the blast")
                .define("enabled", true);
        RADIATION_MINUTES = b.comment("How long (real minutes) the fallout stays dangerous. Intensity halves five times over this period")
                .defineInRange("fallDurationMinutes", 20, 1, 600);
        b.pop();

        b.push("effects");
        PARTICLE_DENSITY = b.comment("Multiplier for mushroom-cloud particles. Lower it (0.2-0.5) if the cloud lags weak clients")
                .defineInRange("particleDensity", 1.0D, 0.05D, 2.0D);
        b.pop();

        b.push("detonation");
        REDSTONE_FUSE_TICKS = b.comment("Countdown (ticks) after a bomb receives a redstone signal")
                .defineInRange("redstoneFuseTicks", 100, 0, 72000);
        REMOTE_FUSE_TICKS = b.comment("Countdown (ticks) after the remote detonator is fired")
                .defineInRange("remoteFuseTicks", 60, 0, 72000);
        b.pop();

        SPEC = b.build();
    }

    private NukeConfig() {}
}
