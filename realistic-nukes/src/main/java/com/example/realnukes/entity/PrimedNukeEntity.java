package com.example.realnukes.entity;

import com.example.realnukes.NukeConfig;
import com.example.realnukes.NukeTier;
import com.example.realnukes.radiation.RadiationData;
import com.example.realnukes.registry.ModBlocks;
import com.example.realnukes.registry.ModEntities;
import com.example.realnukes.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import java.util.Arrays;
import java.util.List;

/**
 * A primed nuclear bomb. Phase 1: audible countdown. Phase 2: the blast, spread over many ticks so the server survives:
 *  - flash (particles + flash-blindness for everyone who can see it), thermal pulse (burns whatever has line of sight)
 *  - shockwave: columns around ground zero are processed nearest-first within a per-tick time budget;
 *    a crater (bowl) is vaporised, beyond it blocks fall only if their blast resistance is below the local overpressure
 *    and only down to a depth that shrinks with distance (so deep shelters and obsidian survive)
 *  - overpressure front for entities (damage depends on line-of-sight shielding)
 *  - mushroom cloud made of particles, then a wind-driven radioactive fallout plume (RadiationData)
 * All state is saved, so an interrupted blast resumes after a chunk/world reload.
 */
public class PrimedNukeEntity extends Entity {
    private static final EntityDataAccessor<Integer> FUSE = SynchedEntityData.defineId(PrimedNukeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TIER = SynchedEntityData.defineId(PrimedNukeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DETONATED = SynchedEntityData.defineId(PrimedNukeEntity.class, EntityDataSerializers.BOOLEAN);

    private static final int OFFSET = 1024;                 // packing offset for column dx/dz
    private static final int MUSHROOM_TICKS = 560;          // ~28 s
    private static final double POWER = 150.0D;             // overpressure scale vs. block blast resistance
    private static final double MAX_SCOUR = 7.0D;           // max depth of terrain removal outside the crater
    private static final double CRATER_SQUASH = 2.2D;       // crater is a bowl: depth = radius / this
    private static final int MAX_DEBRIS = 250;
    private static final int BLOCK_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;   // no neighbour cascades

    private int totalFuse;
    private int blastTick;
    private int colIndex;
    private long[] columns;
    private double shockFront;
    private int debrisCount;
    private float windAngle;
    private boolean radiationRegistered;

    public PrimedNukeEntity(EntityType<? extends PrimedNukeEntity> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
        this.setNoGravity(true);
        this.windAngle = level.random.nextFloat() * Mth.TWO_PI;
    }

    public PrimedNukeEntity(Level level, double x, double y, double z, NukeTier tier, int fuse) {
        this(ModEntities.PRIMED_NUKE.get(), level);
        setPos(x, y, z);
        this.entityData.set(TIER, tier.ordinal());
        this.entityData.set(FUSE, fuse);
        this.totalFuse = Math.max(1, fuse);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(FUSE, 80);
        entityData.define(TIER, 0);
        entityData.define(DETONATED, false);
    }

    public int getFuse() {
        return entityData.get(FUSE);
    }

    public NukeTier getTier() {
        return NukeTier.byOrdinal(entityData.get(TIER));
    }

    public boolean isDetonated() {
        return entityData.get(DETONATED);
    }

    public BlockState getBlockState() {
        return ModBlocks.nukeFor(getTier()).defaultBlockState();
    }

    // ------------------------------------------------------------------ entity plumbing

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Tier", entityData.get(TIER));
        tag.putInt("Fuse", entityData.get(FUSE));
        tag.putInt("TotalFuse", totalFuse);
        tag.putBoolean("Detonated", isDetonated());
        tag.putInt("BlastTick", blastTick);
        tag.putInt("ColIndex", colIndex);
        tag.putDouble("Shock", shockFront);
        tag.putInt("Debris", debrisCount);
        tag.putFloat("Wind", windAngle);
        tag.putBoolean("RadReg", radiationRegistered);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(TIER, tag.getInt("Tier"));
        entityData.set(FUSE, tag.getInt("Fuse"));
        totalFuse = Math.max(1, tag.getInt("TotalFuse"));
        entityData.set(DETONATED, tag.getBoolean("Detonated"));
        blastTick = tag.getInt("BlastTick");
        colIndex = tag.getInt("ColIndex");
        shockFront = tag.getDouble("Shock");
        debrisCount = tag.getInt("Debris");
        if (tag.contains("Wind")) windAngle = tag.getFloat("Wind");
        radiationRegistered = tag.getBoolean("RadReg");
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean ignoreExplosion() {
        return true;
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel sl)) {
            return;
        }
        if (!isDetonated()) {
            fuseTick(sl);
        } else {
            blastStep(sl);
        }
    }

    private void fuseTick(ServerLevel sl) {
        int fuse = entityData.get(FUSE);
        if (totalFuse <= 0) {
            totalFuse = Math.max(1, fuse);
        }
        if (fuse <= 0) {
            entityData.set(DETONATED, true);
            blastTick = 0;
            return;
        }
        entityData.set(FUSE, fuse - 1);
        int interval = fuse > 400 ? 40 : (fuse > 200 ? 20 : (fuse > 60 ? 10 : 5));
        if (fuse % interval == 0) {
            float pitch = Mth.clamp(0.8F + 1.2F * (1F - (float) fuse / totalFuse), 0.5F, 2.0F);
            sl.playSound(null, getX(), getY(), getZ(), ModSounds.BEEP.get(), SoundSource.BLOCKS, 5.0F, pitch);
        }
    }

    // ------------------------------------------------------------------ blast

    private void blastStep(ServerLevel sl) {
        NukeTier tier = getTier();
        double radius = tier.effectiveRadius();
        double craterR = radius * 0.42D;
        double thermalR = radius * 1.5D;
        Vec3 c = new Vec3(getX(), getY() + 0.5D, getZ());

        if (blastTick == 0) {
            startBlast(sl, c, radius, thermalR);
        }
        if (columns == null) {
            columns = buildColumns((int) Math.ceil(thermalR));
        }
        if (colIndex < columns.length) {
            processColumns(sl, c, radius, craterR, thermalR);
        }
        if (NukeConfig.ENTITY_DAMAGE.get() && blastTick >= 1) {
            entityShock(sl, c, radius);
        }
        if (blastTick == 1) {
            registerFallout(sl, radius, tier);
        }
        mushroom(sl, c, radius);

        blastTick++;
        if (colIndex >= columns.length && blastTick > MUSHROOM_TICKS) {
            discard();
        }
    }

    private void startBlast(ServerLevel sl, Vec3 c, double radius, double thermalR) {
        sl.playSound(null, c.x, c.y, c.z, ModSounds.BLAST.get(), SoundSource.HOSTILE, 80.0F, 1.0F);
        sl.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 60.0F, 0.5F);

        // flash: particles for everyone nearby, blindness for those who can actually see it
        double blindRange = Math.max(300D, radius * 8D);
        for (ServerPlayer p : sl.players()) {
            Vec3 eye = p.getEyePosition();
            double d = eye.distanceTo(c);
            if (d < 600D) {
                sl.sendParticles(p, ParticleTypes.FLASH, true, c.x, c.y + 3D, c.z, 6, 4D, 4D, 4D, 0D);
                sl.sendParticles(p, ParticleTypes.EXPLOSION_EMITTER, true, c.x, c.y + 2D, c.z, 4, radius * 0.1D, 1D, radius * 0.1D, 0D);
            }
            if (!NukeConfig.BLINDNESS.get() || p.isSpectator() || d > blindRange) {
                continue;
            }
            boolean visible = d > 200D || losClear(sl, c, eye, p);
            if (!visible) {
                continue;
            }
            double facing = p.getLookAngle().dot(c.subtract(eye).normalize());
            double strength = (1D - d / blindRange) * (facing > 0.2D ? 1D : 0.35D);
            int duration = (int) (40 + 360 * strength);
            p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, duration, 0, false, false));
        }

        // thermal pulse: only what has a clear line of sight to the fireball burns
        if (NukeConfig.ENTITY_DAMAGE.get()) {
            AABB box = new AABB(c, c).inflate(thermalR);
            for (LivingEntity le : sl.getEntitiesOfClass(LivingEntity.class, box)) {
                if (le instanceof Player pl && pl.isSpectator()) {
                    continue;
                }
                double d = le.position().distanceTo(c);
                if (d > thermalR || !losClear(sl, c, le.getEyePosition(), le)) {
                    continue;
                }
                double f = 1D - d / thermalR;
                le.setSecondsOnFire((int) (4 + 24 * f));
                le.hurt(sl.damageSources().inFire(), (float) (60D * f * f));
            }
        }
    }

    private boolean losClear(ServerLevel sl, Vec3 from, Vec3 to, Entity context) {
        Vec3 mid = from.add(to).scale(0.5D);
        if (!sl.isLoaded(BlockPos.containing(mid))) {
            return false;   // never let a long ray force-load chunks
        }
        BlockHitResult hit = sl.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, context));
        return hit.getType() == HitResult.Type.MISS;
    }

    // ---- columns (nearest first, so the wave moves outward)

    private static long[] buildColumns(int maxR) {
        int r2 = maxR * maxR;
        long[] tmp = new long[(int) (Math.PI * r2) + 8 * maxR + 64];
        int n = 0;
        for (int dx = -maxR; dx <= maxR; dx++) {
            for (int dz = -maxR; dz <= maxR; dz++) {
                int d2 = dx * dx + dz * dz;
                if (d2 > r2) {
                    continue;
                }
                tmp[n++] = ((long) d2 << 32) | ((long) (dx + OFFSET) << 16) | (long) (dz + OFFSET);
            }
        }
        long[] out = Arrays.copyOf(tmp, n);
        Arrays.sort(out);
        return out;
    }

    private void processColumns(ServerLevel sl, Vec3 c, double radius, double craterR, double thermalR) {
        boolean doBlocks = NukeConfig.BLOCK_DAMAGE.get();
        boolean doFire = NukeConfig.FIRE_ENABLED.get();
        if (!doBlocks && !doFire) {
            colIndex = columns.length;
            return;
        }
        long deadline = System.nanoTime() + NukeConfig.TICK_BUDGET_MS.get() * 1_000_000L;
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        int cx = Mth.floor(c.x);
        int cy = Mth.floor(c.y);
        int cz = Mth.floor(c.z);
        int minY = sl.getMinBuildHeight();
        int maxY = sl.getMaxBuildHeight() - 1;
        WorldBorder border = sl.getWorldBorder();

        while (colIndex < columns.length && System.nanoTime() < deadline) {
            long key = columns[colIndex++];
            int d2 = (int) (key >>> 32);
            int dx = (int) ((key >>> 16) & 0xFFFFL) - OFFSET;
            int dz = (int) (key & 0xFFFFL) - OFFSET;
            double hd = Math.sqrt(d2);
            int x = cx + dx;
            int z = cz + dz;
            mp.set(x, cy, z);
            if (!sl.isLoaded(mp) || !border.isWithinBounds(mp)) {
                continue;   // never touch (and thereby load) unloaded chunks
            }
            if (doBlocks && hd <= radius) {
                destroyColumn(sl, mp, x, z, dx, dz, hd, radius, craterR, cy, minY, maxY);
            }
            if (doFire && hd >= radius * 0.5D) {
                igniteColumn(sl, mp, x, z, hd, thermalR);
            }
        }
    }

    private void destroyColumn(ServerLevel sl, BlockPos.MutableBlockPos mp, int x, int z, int dx, int dz,
                               double hd, double radius, double craterR, int cy, int minY, int maxY) {
        double h2 = hd * hd;
        int ext = (int) Math.sqrt(Math.max(0D, radius * radius - h2));
        int top = Math.min(maxY, cy + ext);
        int bottom;
        if (hd <= craterR) {
            int depth = (int) Math.ceil(Math.sqrt(Math.max(0D, craterR * craterR - h2)) / CRATER_SQUASH);
            bottom = Math.max(minY, cy - depth);
        } else {
            int surface = sl.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            double scour = MAX_SCOUR * (radius - hd) / Math.max(1D, radius - craterR);
            bottom = Math.max(minY, Math.max(surface - 1 - (int) scour, cy - ext));
        }
        RandomSource rnd = sl.random;
        for (int y = bottom; y <= top; y++) {
            int dy = y - cy;
            double d = Math.sqrt(h2 + (double) dy * dy);
            if (d > radius) {
                continue;
            }
            mp.set(x, y, z);
            BlockState st = sl.getBlockState(mp);
            if (st.isAir() || st.getDestroySpeed(sl, mp) < 0.0F) {
                continue;   // air, bedrock, barriers...
            }
            double squashed = dy * CRATER_SQUASH;
            double dc = dy < 0 ? Math.sqrt(h2 + squashed * squashed) : d;
            boolean kill;
            if (dc <= craterR) {
                kill = true;
            } else {
                double f = 1D - d / radius;
                double overpressure = POWER * f * f * f * (0.8D + 0.4D * rnd.nextDouble());
                kill = st.getBlock().getExplosionResistance() <= overpressure;
            }
            if (!kill) {
                continue;
            }
            if (debrisCount < MAX_DEBRIS && dc > craterR * 0.55D && rnd.nextInt(90) == 0
                    && !st.hasBlockEntity() && st.getFluidState().isEmpty()) {
                launch(sl, mp, st, dx, dz, dy);
            } else {
                sl.setBlock(mp, Blocks.AIR.defaultBlockState(), BLOCK_FLAGS);
            }
        }
    }

    private void launch(ServerLevel sl, BlockPos.MutableBlockPos mp, BlockState st, int dx, int dz, int dy) {
        FallingBlockEntity debris = FallingBlockEntity.fall(sl, mp.immutable(), st);
        Vec3 dir = new Vec3(dx, Math.max(dy, 2), dz).normalize();
        double speed = 0.9D + sl.random.nextDouble() * 1.1D;
        debris.setDeltaMovement(dir.x * speed, Math.abs(dir.y) * speed + 0.6D, dir.z * speed);
        debris.dropItem = false;
        debrisCount++;
    }

    private void igniteColumn(ServerLevel sl, BlockPos.MutableBlockPos mp, int x, int z, double hd, double thermalR) {
        if (hd > thermalR) {
            return;
        }
        int topY = sl.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        mp.set(x, topY - 1, z);
        boolean flammable = sl.getBlockState(mp).isFlammable(sl, mp, Direction.UP);
        float chance = (flammable ? 0.5F : 0.015F) * (float) (1D - hd / thermalR);
        if (sl.random.nextFloat() >= chance) {
            return;
        }
        mp.set(x, topY, z);
        if (sl.getBlockState(mp).isAir() && BaseFireBlock.canBePlacedAt(sl, mp, Direction.UP)) {
            sl.setBlock(mp, BaseFireBlock.getState(sl, mp), 3);
        }
    }

    // ---- entities

    private void entityShock(ServerLevel sl, Vec3 c, double radius) {
        double outerMax = radius * 1.35D;
        double prev = shockFront;
        shockFront = Math.min(outerMax, shockFront + 7.0D);
        if (shockFront <= prev) {
            return;
        }
        AABB box = new AABB(c, c).inflate(shockFront);
        List<Entity> found = sl.getEntities(this, box, e -> !(e instanceof PrimedNukeEntity));
        for (Entity e : found) {
            Vec3 center = e.getBoundingBox().getCenter();
            double d = center.distanceTo(c);
            if (d <= prev || d > shockFront) {
                continue;
            }
            if (e instanceof ItemEntity || e instanceof ExperienceOrb) {
                if (d < radius * 0.6D) {
                    e.discard();   // vaporised
                }
                continue;
            }
            if (e instanceof Player p && p.isSpectator()) {
                continue;
            }
            double f = Math.max(0D, 1D - d / outerMax);
            float exposure = e instanceof LivingEntity ? exposure(sl, c, e) : 1.0F;
            float damage = (float) (260D * Math.pow(f, 2.2D)) * exposure;
            if (damage > 0.5F) {
                e.hurt(sl.damageSources().explosion(this, null), damage);
            }
            Vec3 dir = center.subtract(c).normalize();
            double kb = Math.min(5.0D, 7.0D * f * f * exposure);
            e.setDeltaMovement(e.getDeltaMovement().add(dir.x * kb, 0.3D * kb + 0.1D, dir.z * kb));
            e.hurtMarked = true;
        }
    }

    /** 1.0 = fully exposed, 0.12 = shielded by blocks on the straight path to the fireball. */
    private float exposure(ServerLevel sl, Vec3 c, Entity e) {
        Vec3 target = e.getBoundingBox().getCenter();
        Vec3 mid = c.add(target).scale(0.5D);
        if (!sl.isLoaded(BlockPos.containing(mid))) {
            return 0.3F;
        }
        BlockHitResult hit = sl.clip(new ClipContext(c, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e));
        return hit.getType() == HitResult.Type.MISS ? 1.0F : 0.12F;
    }

    private void registerFallout(ServerLevel sl, double radius, NukeTier tier) {
        if (radiationRegistered || !NukeConfig.RADIATION_ENABLED.get()) {
            return;
        }
        radiationRegistered = true;
        long duration = NukeConfig.RADIATION_MINUTES.get() * 1200L;
        RadiationData.get(sl).add(new RadiationData.Zone(getX(), getY(), getZ(),
                Math.cos(windAngle), Math.sin(windAngle), radius * 0.9D, radius * 3.6D, radius * 1.1D,
                sl.getGameTime(), duration, tier.fallout));
    }

    // ------------------------------------------------------------------ mushroom cloud (particles)

    private void emit(ServerLevel sl, ParticleOptions type, double x, double y, double z, int count,
                      double sx, double sy, double sz, double speed) {
        int n = Math.max(1, (int) Math.round(count * NukeConfig.PARTICLE_DENSITY.get()));
        for (ServerPlayer p : sl.players()) {
            if (p.distanceToSqr(x, y, z) < 500D * 500D) {
                sl.sendParticles(p, type, true, x, y, z, n, sx, sy, sz, speed);
            }
        }
    }

    private void mushroom(ServerLevel sl, Vec3 c, double radius) {
        int t = blastTick;
        if (t > MUSHROOM_TICKS || t % 2 != 0) {
            return;
        }
        RandomSource rnd = sl.random;
        double maxH = Math.max(20D, Math.min(radius * 2.4D, sl.getMaxBuildHeight() - c.y - 6D));
        double prog = 1D - Math.exp(-t / 110D);
        double h = maxH * prog;
        double stemR = Math.max(2D, radius * 0.10D);
        double capProg = 1D - Math.exp(-t / 140D);
        double capMajor = radius * 0.42D * capProg + 1D;
        double capMinor = radius * 0.20D * capProg + 1D;
        double capY = c.y + h;

        // initial fireball
        if (t < 40) {
            for (int i = 0; i < 2; i++) {
                emit(sl, ParticleTypes.EXPLOSION_EMITTER,
                        c.x + (rnd.nextDouble() - 0.5D) * radius * 0.5D, c.y + rnd.nextDouble() * radius * 0.25D,
                        c.z + (rnd.nextDouble() - 0.5D) * radius * 0.5D, 1, 0D, 0D, 0D, 0D);
            }
        }

        // stem
        for (int i = 0; i < 3; i++) {
            double frac = rnd.nextDouble();
            double yy = c.y + 1D + frac * h;
            double w = stemR * (1.5D - 0.7D * frac);
            emit(sl, ParticleTypes.CAMPFIRE_COSY_SMOKE, c.x, yy, c.z, 3, w * 0.5D, 1D, w * 0.5D, 0D);
            if (t < 280 && frac < 0.7D) {
                emit(sl, ParticleTypes.FLAME, c.x, yy, c.z, 2, w * 0.4D, 1D, w * 0.4D, 0.01D);
            }
        }

        // dust skirt around the base
        if (t < 240) {
            double spread = stemR * 2.5D + prog * radius * 0.3D;
            emit(sl, ParticleTypes.LARGE_SMOKE, c.x, c.y + 1D, c.z, 6, spread, 0.8D, spread, 0.02D);
        }

        // cap: a torus of smoke and fire
        for (int i = 0; i < 4; i++) {
            double a = rnd.nextDouble() * Math.PI * 2D;
            double b = rnd.nextDouble() * Math.PI * 2D;
            double ring = capMajor + capMinor * Math.cos(b);
            double px = c.x + Math.cos(a) * ring;
            double pz = c.z + Math.sin(a) * ring;
            double py = capY + capMinor * Math.sin(b) * 0.8D;
            emit(sl, ParticleTypes.CAMPFIRE_COSY_SMOKE, px, py, pz, 2, capMinor * 0.25D, capMinor * 0.2D, capMinor * 0.25D, 0D);
            if (t < 320) {
                emit(sl, ParticleTypes.FLAME, px, py, pz, 1, capMinor * 0.2D, capMinor * 0.15D, capMinor * 0.2D, 0.01D);
            }
        }

        // condensation cloud on the cap, shock ring on the ground
        if (t > 20 && t < 300) {
            double a = rnd.nextDouble() * Math.PI * 2D;
            emit(sl, ParticleTypes.CLOUD, c.x + Math.cos(a) * capMajor, capY + capMinor * 0.6D, c.z + Math.sin(a) * capMajor,
                    3, capMinor * 0.3D, capMinor * 0.15D, capMinor * 0.3D, 0.01D);
        }
        if (t <= 60) {
            double ringR = Math.min(radius * 1.3D, 7D * t);
            for (int i = 0; i < 3; i++) {
                double a = rnd.nextDouble() * Math.PI * 2D;
                emit(sl, ParticleTypes.CLOUD, c.x + Math.cos(a) * ringR, c.y + 0.5D, c.z + Math.sin(a) * ringR,
                        6, 2D, 0.5D, 2D, 0.02D);
            }
        }
    }
}
