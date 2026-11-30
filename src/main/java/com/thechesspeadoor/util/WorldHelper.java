package com.thechesspeadoor.util;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Small world queries shared by the monster, the pieces and the night director (server side). */
public final class WorldHelper {
    private WorldHelper() {}

    /** True if {@code viewer} looks at {@code target} (view·dir &gt; threshold) with line of sight. */
    public static boolean isLookingAt(LivingEntity viewer, Entity target, double threshold) {
        Vec3 look = viewer.getViewVector(1.0F).normalize();
        Vec3 eye = viewer.getEyePosition();
        // aim at the middle of the target so that tall entities count when the head is off-screen
        Vec3 to = target.position().add(0, target.getBbHeight() * 0.6, 0).subtract(eye);
        double len = to.length();
        if (len < 1.0E-4) return true;
        double dot = look.dot(to.scale(1.0 / len));
        // allow a larger cone for close / wide targets
        double widen = Math.atan2(target.getBbWidth() * 0.5 + 0.3, len);
        double effective = Math.cos(Math.max(0.0, Math.acos(Mth.clamp(threshold, -1.0, 1.0)) + widen * 0.5));
        return dot > effective && viewer.hasLineOfSight(target);
    }

    /** Horizontal unit vector (x, 0, z) from {@code from} to {@code to}; zero if coincident. */
    public static Vec3 horizontalDir(Vec3 from, Vec3 to) {
        Vec3 d = new Vec3(to.x - from.x, 0, to.z - from.z);
        double len = d.length();
        return len < 1.0E-6 ? Vec3.ZERO : d.scale(1.0 / len);
    }

    public static boolean isStandable(ServerLevel level, EntityType<?> type, double x, double y, double z) {
        BlockPos feet = BlockPos.containing(x, y, z);
        if (!level.hasChunkAt(feet)) return false;
        BlockPos below = feet.below();
        BlockState ground = level.getBlockState(below);
        if (!ground.isFaceSturdy(level, below, Direction.UP)) return false;
        AABB box = type.getSpawnAABB(x, y, z);
        return level.noCollision(box) && !level.containsAnyLiquid(box);
    }

    /**
     * Searches a ground position at {@code minDist..maxDist} (horizontal) from {@code center}.
     * When {@code sameFloor}, searches near the centre's Y (indoors); otherwise uses the surface heightmap.
     */
    @Nullable
    public static Vec3 findSpawn(ServerLevel level, EntityType<?> type, Vec3 center, double minDist, double maxDist,
                                 boolean sameFloor, RandomSource random, int attempts) {
        for (int i = 0; i < attempts; i++) {
            double ang = random.nextDouble() * Math.PI * 2.0;
            double dist = minDist + random.nextDouble() * (maxDist - minDist);
            double x = center.x + Math.cos(ang) * dist;
            double z = center.z + Math.sin(ang) * dist;
            Vec3 p = groundAt(level, type, x, z, center.y, sameFloor);
            if (p != null) return p;
        }
        return null;
    }

    /** Like {@link #findSpawn} but only accepts positions outside the player's field of view. */
    @Nullable
    public static Vec3 findSpawnBehind(ServerLevel level, EntityType<?> type, Player player, double minDist, double maxDist,
                                       RandomSource random, int attempts) {
        Vec3 look = player.getViewVector(1.0F);
        Vec3 flatLook = new Vec3(look.x, 0, look.z);
        flatLook = flatLook.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : flatLook.normalize();
        for (int i = 0; i < attempts; i++) {
            // behind: angle within +-70 degrees of the opposite view direction
            double base = Math.atan2(-flatLook.z, -flatLook.x);
            double ang = base + (random.nextDouble() - 0.5) * Math.toRadians(140);
            double dist = minDist + random.nextDouble() * (maxDist - minDist);
            double x = player.getX() + Math.cos(ang) * dist;
            double z = player.getZ() + Math.sin(ang) * dist;
            Vec3 p = groundAt(level, type, x, z, player.getY(), true);
            if (p == null) p = groundAt(level, type, x, z, player.getY(), false);
            if (p != null) return p;
        }
        return null;
    }

    /** Finds a standable Y at column (x, z): near {@code refY} when {@code sameFloor}, else on the surface. */
    @Nullable
    public static Vec3 groundAt(ServerLevel level, EntityType<?> type, double x, double z, double refY, boolean sameFloor) {
        BlockPos col = BlockPos.containing(x, refY, z);
        if (!level.hasChunkAt(col)) return null;
        if (sameFloor) {
            int base = Mth.floor(refY);
            for (int dy = 0; dy <= 4; dy++) {
                for (int sign = -1; sign <= 1; sign += 2) {
                    int y = base + dy * sign;
                    if (isStandable(level, type, x, y, z)) return new Vec3(x, y, z);
                    if (dy == 0) break;
                }
            }
            return null;
        }
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
        for (int y = top; y >= top - 3; y--) {
            if (isStandable(level, type, x, y, z)) return new Vec3(x, y, z);
        }
        return null;
    }

    /** True if the block above the entity's head column has no sky access (roof above). */
    public static boolean isIndoors(ServerLevel level, Entity e) {
        BlockPos head = BlockPos.containing(e.getX(), e.getEyeY(), e.getZ());
        return !level.canSeeSky(head);
    }

    /**
     * Finds the base block (lowest log above ground) of a tree trunk in the given column, or null.
     * Uses the no-leaves heightmap: a trunk column has a log right below the heightmap top.
     */
    @Nullable
    public static BlockPos trunkBaseAt(ServerLevel level, int x, int z) {
        BlockPos probe = new BlockPos(x, level.getMinY(), z);
        if (!level.hasChunkAt(probe)) return null;
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, top - 1, z);
        if (!level.getBlockState(m).is(BlockTags.LOGS)) return null;
        int logs = 0;
        while (m.getY() > level.getMinY() && level.getBlockState(m).is(BlockTags.LOGS) && logs < 24) {
            m.move(Direction.DOWN);
            logs++;
        }
        if (logs < 2) return null;
        BlockState ground = level.getBlockState(m);
        if (!ground.isFaceSturdy(level, m, Direction.UP)) return null;
        return m.above().immutable();
    }

    /** Samples random columns in a ring and returns the first tree trunk base found, or null. */
    @Nullable
    public static BlockPos findTrunk(ServerLevel level, Vec3 center, double minDist, double maxDist, RandomSource random, int samples) {
        for (int i = 0; i < samples; i++) {
            double ang = random.nextDouble() * Math.PI * 2.0;
            double dist = minDist + random.nextDouble() * (maxDist - minDist);
            int x = Mth.floor(center.x + Math.cos(ang) * dist);
            int z = Mth.floor(center.z + Math.sin(ang) * dist);
            BlockPos base = trunkBaseAt(level, x, z);
            if (base != null && Math.abs(base.getY() - center.y) < 12) return base;
        }
        return null;
    }

    /**
     * Position on the far side of {@code trunk} as seen from {@code viewer}, optionally shifted sideways
     * ({@code side} in blocks) so that the entity half-peeks around the trunk. Null if not standable.
     */
    @Nullable
    public static Vec3 behindTrunk(ServerLevel level, EntityType<?> type, BlockPos trunk, Vec3 viewer, double back, double side) {
        Vec3 c = Vec3.atBottomCenterOf(trunk);
        Vec3 dir = horizontalDir(viewer, c);
        if (dir == Vec3.ZERO) return null;
        Vec3 perp = new Vec3(-dir.z, 0, dir.x);
        double[] sides = {side, -side, 0.0};
        for (double s : sides) {
            Vec3 p = c.add(dir.scale(back)).add(perp.scale(s));
            for (int dy = 0; dy <= 1; dy++) {
                if (isStandable(level, type, p.x, trunk.getY() + dy, p.z)) return new Vec3(p.x, trunk.getY() + dy, p.z);
                if (isStandable(level, type, p.x, trunk.getY() - dy, p.z)) return new Vec3(p.x, trunk.getY() - dy, p.z);
            }
        }
        return null;
    }

    public static void particles(ServerLevel level, ParticleOptions particle, Entity e, int count, double speed) {
        level.sendParticles(particle, e.getX(), e.getY() + e.getBbHeight() * 0.5, e.getZ(), count,
                e.getBbWidth() * 0.6, e.getBbHeight() * 0.4, e.getBbWidth() * 0.6, speed);
    }

    /** Block-crack particles of the floor block below {@code pos}. */
    public static void floorCrack(ServerLevel level, BlockPos feet, double radius, int count) {
        BlockState floor = level.getBlockState(feet.below());
        if (floor.isAir()) floor = level.getBlockState(feet.below(2));
        if (floor.isAir()) return;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, floor),
                feet.getX() + 0.5, feet.getY() + 0.1, feet.getZ() + 0.5, count, radius, 0.1, radius, 0.15);
    }
}
