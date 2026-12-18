package com.example.realnukes.radiation;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;

/**
 * Persistent list of fallout plumes of one dimension. A plume starts at ground zero, stretches downwind over ~30 s,
 * narrows with distance and decays like a half-life (halves five times over its duration).
 * Roofs and depth shield: no sky = x0.25, deeper than 8 blocks below the surface = x0.03.
 */
public class RadiationData extends SavedData {
    public static final String NAME = "realnukes_radiation";

    public record Zone(double x, double y, double z, double dirX, double dirZ,
                       double core, double length, double width, long start, long duration, float strength) {
        CompoundTag toTag() {
            CompoundTag t = new CompoundTag();
            t.putDouble("x", x);
            t.putDouble("y", y);
            t.putDouble("z", z);
            t.putDouble("dx", dirX);
            t.putDouble("dz", dirZ);
            t.putDouble("core", core);
            t.putDouble("len", length);
            t.putDouble("wid", width);
            t.putLong("start", start);
            t.putLong("dur", duration);
            t.putFloat("str", strength);
            return t;
        }

        static Zone fromTag(CompoundTag t) {
            return new Zone(t.getDouble("x"), t.getDouble("y"), t.getDouble("z"), t.getDouble("dx"), t.getDouble("dz"),
                    t.getDouble("core"), t.getDouble("len"), t.getDouble("wid"), t.getLong("start"), t.getLong("dur"), t.getFloat("str"));
        }
    }

    private final List<Zone> zones = new ArrayList<>();

    public RadiationData() {
    }

    public static RadiationData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(RadiationData::load, RadiationData::new, NAME);
    }

    public static RadiationData load(CompoundTag tag) {
        RadiationData data = new RadiationData();
        ListTag list = tag.getList("Zones", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            data.zones.add(Zone.fromTag(list.getCompound(i)));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Zone z : zones) {
            list.add(z.toTag());
        }
        tag.put("Zones", list);
        return tag;
    }

    public void add(Zone zone) {
        zones.add(zone);
        setDirty();
    }

    public List<Zone> zones() {
        return zones;
    }

    public boolean isEmpty() {
        return zones.isEmpty();
    }

    public void prune(long now) {
        if (zones.removeIf(z -> now - z.start() > z.duration())) {
            setDirty();
        }
    }

    /** Dose-rate indicator, roughly 0..1.5 (1.0 = serious). */
    public float intensityAt(ServerLevel level, double px, double py, double pz) {
        if (zones.isEmpty()) {
            return 0F;
        }
        long now = level.getGameTime();
        double total = 0D;
        for (Zone z : zones) {
            total += zoneIntensity(z, now, px, pz);
        }
        if (total <= 0D) {
            return 0F;
        }
        BlockPos bp = BlockPos.containing(px, py + 1D, pz);
        if (!level.canSeeSky(bp)) {
            int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING, bp.getX(), bp.getZ());
            total *= (surface - py > 8D) ? 0.03D : 0.25D;
        }
        return (float) total;
    }

    private static double zoneIntensity(Zone z, long now, double px, double pz) {
        long age = now - z.start();
        if (age < 0L || age > z.duration()) {
            return 0D;
        }
        double half = Math.max(1D, z.duration() / 5D);
        double decay = Math.pow(0.5D, age / half);

        double dx = px - z.x();
        double dz = pz - z.z();
        double core = Math.hypot(dx, dz) < z.core() ? 1.4D : 0D;

        double reach = z.length() * Math.min(1D, age / 600D);
        double along = Mth.clamp(dx * z.dirX() + dz * z.dirZ(), 0D, reach);
        double lat = Math.hypot(px - (z.x() + z.dirX() * along), pz - (z.z() + z.dirZ() * along));
        double width = z.width() * (0.35D + 0.65D * (1D - along / Math.max(1D, z.length())));
        double plume = lat < width ? (1D - lat / width) * (1D - 0.7D * along / Math.max(1D, z.length())) : 0D;

        return Math.max(plume, core) * z.strength() * decay;
    }
}
