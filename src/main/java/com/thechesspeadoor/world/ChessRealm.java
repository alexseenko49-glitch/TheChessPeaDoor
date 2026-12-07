package com.thechesspeadoor.world;

import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.registry.ModBlocks;
import com.thechesspeadoor.registry.ModSounds;
import net.fabricmc.fabric.api.object.builder.v1.world.poi.PointOfInterestHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.Optional;
import java.util.Set;

/**
 * v4 the Chess Realm dimension (ARCHITECTURE.md section 28): dimension key, portal travel (find-or-build the
 * matching portal on the other side, like the vanilla {@code PortalForcer}, using a POI type for the search).
 * The realm itself is data-driven: {@code data/thechesspeadoor/dimension/chess_realm.json},
 * {@code dimension_type/chess_realm.json}; since v5 its own chessboard generator ({@code world.gen}) and four biomes.
 */
public final class ChessRealm {
    public static final ResourceKey<Level> REALM = ResourceKey.create(Registries.DIMENSION, TheChessPeaDoor.id("chess_realm"));
    public static final ResourceKey<PoiType> PORTAL_POI = ResourceKey.create(Registries.POINT_OF_INTEREST_TYPE, TheChessPeaDoor.id("chess_portal"));
    /** Search radius for an existing portal at the destination. */
    public static final int SEARCH_RADIUS = 64;

    private ChessRealm() {}

    public static void init() {
        PointOfInterestHelper.register(PORTAL_POI.identifier(), 0, 1, ModBlocks.CHESS_PORTAL);
    }

    public static boolean isRealm(Level level) {
        return level != null && level.dimension() == REALM;
    }

    /** Realm <-> overworld (any other dimension leads into the realm). */
    @Nullable
    public static ServerLevel destinationLevel(ServerLevel from) {
        return from.getServer().getLevel(isRealm(from) ? Level.OVERWORLD : REALM);
    }

    /** Called by the portal block: find or build the exit portal and stand the entity next to it. */
    @Nullable
    public static TeleportTransition portalDestination(ServerLevel from, Entity entity, BlockPos portalPos) {
        ServerLevel to = destinationLevel(from);
        if (to == null) {
            TheChessPeaDoor.LOGGER.warn("Chess Realm dimension missing - is the datapack loaded?");
            return null;
        }
        BlockPos min = findOrBuildPortal(to, BlockPos.containing(entity.getX(), entity.getY(), entity.getZ()));
        if (min == null) return null;
        Vec3 arrival = arrivalSpot(to, min);
        return new TeleportTransition(to, arrival, Vec3.ZERO, entity.getYRot(), entity.getXRot(), Set.of(),
                TeleportTransition.PLACE_PORTAL_TICKET.then(e -> e.level().playSound(null, e.getX(), e.getY(), e.getZ(),
                        ModSounds.PORTAL_TRAVEL, SoundSource.PLAYERS, 1.0F, 1.0F)));
    }

    /** North-west hole cell of a portal near {@code near} in {@code level}; builds one on the surface if none. */
    @Nullable
    public static BlockPos findOrBuildPortal(ServerLevel level, BlockPos near) {
        BlockPos target = level.getWorldBorder().clampToBounds(near.getX(), near.getY(), near.getZ());
        Optional<BlockPos> found = findPortal(level, target);
        if (found.isPresent()) return ChessPortalFrame.holeMin(level, found.get());
        BlockPos min = surfaceSpot(level, target);
        if (min == null) return null;
        ChessPortalFrame.build(level, min);
        return min;
    }

    public static Optional<BlockPos> findPortal(ServerLevel level, BlockPos near) {
        PoiManager poi = level.getPoiManager();
        poi.ensureLoadedAndValid(level, near, SEARCH_RADIUS);
        return poi.getInSquare(h -> h.is(PORTAL_POI), near, SEARCH_RADIUS, PoiManager.Occupancy.ANY)
                .map(PoiRecord::getPos)
                .filter(p -> ChessPortalFrame.isPortal(level.getBlockState(p)))
                .min(Comparator.comparingDouble((BlockPos p) -> p.distSqr(near)).thenComparingInt(BlockPos::getY));
    }

    /** Where to build a new portal: on the surface (over water too), inside the build height. */
    @Nullable
    private static BlockPos surfaceSpot(ServerLevel level, BlockPos target) {
        int x = target.getX(), z = target.getZ();
        if (!level.getWorldBorder().isWithinBounds(new BlockPos(x, 0, z))) return null;
        // v5: the realm's chessboard has bottomless chasms and pools - pick the nearest solid cell (no chunk generation
        // needed to choose it; the platform then covers exactly that 8x8 cell, at the plateau's own height so that a
        // tree or spire standing on the cell cannot lift the portal)
        Integer plateau = null;
        if (level.getChunkSource().getGenerator() instanceof com.thechesspeadoor.world.gen.ChessboardChunkGenerator gen) {
            BlockPos cell = gen.safeCellSpot(x, z);
            if (cell != null && level.getWorldBorder().isWithinBounds(cell)) {
                x = cell.getX();
                z = cell.getZ();
                plateau = cell.getY();
            }
        }
        // Level#getHeight returns the bottom of the world for chunks that are not loaded yet: make sure the
        // destination chunk (and the ones the platform touches) exist and are fully generated first.
        for (int cx = (x - 4) >> 4; cx <= (x + 7) >> 4; cx++) {
            for (int cz = (z - 4) >> 4; cz <= (z + 7) >> 4; cz++) level.getChunk(cx, cz);
        }
        int y = level.getChunk(x >> 4, z >> 4).getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15) + 1;
        y = Mth.clamp(y, level.getMinY() + 6, level.getMaxY() - 8);
        if (level.dimensionType().hasCeiling()) y = Mth.clamp(target.getY(), level.getMinY() + 6, level.getMaxY() - 8);
        if (plateau != null) {
            y = plateau;
            clearTreesAbove(level, new BlockPos(x, y, z));
        }
        return new BlockPos(x, y, z);
    }

    /** Removes logs/leaves/statue stone above the arrival cell's platform (8x8, up to 24 blocks up). */
    private static void clearTreesAbove(ServerLevel level, BlockPos min) {
        for (int dx = -3; dx <= 4; dx++) {
            for (int dz = -3; dz <= 4; dz++) {
                for (int dy = 4; dy <= 24; dy++) {
                    BlockPos p = min.offset(dx, dy, dz);
                    BlockState s = level.getBlockState(p);
                    if (s.is(net.minecraft.tags.BlockTags.LOGS) || s.is(net.minecraft.tags.BlockTags.LEAVES)) {
                        level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
        }
    }

    /** A free spot right outside the ring (2 blocks of air on a solid floor), else on top of the ring. */
    public static Vec3 arrivalSpot(ServerLevel level, BlockPos min) {
        int[][] spots = {{-2, 0}, {-2, 1}, {3, 0}, {3, 1}, {0, -2}, {1, -2}, {0, 3}, {1, 3}};
        for (int[] s : spots) {
            BlockPos feet = min.offset(s[0], 0, s[1]);
            if (standable(level, feet)) return Vec3.atBottomCenterOf(feet);
        }
        for (int[] s : spots) {
            BlockPos feet = min.offset(s[0], 1, s[1]);
            if (standable(level, feet)) return Vec3.atBottomCenterOf(feet);
        }
        BlockPos onRing = min.offset(-1, 1, 0);
        return Vec3.atBottomCenterOf(onRing);
    }

    private static boolean standable(ServerLevel level, BlockPos feet) {
        BlockState below = level.getBlockState(feet.below());
        return below.isFaceSturdy(level, feet.below(), net.minecraft.core.Direction.UP)
                && level.getBlockState(feet).getCollisionShape(level, feet).isEmpty() && level.getFluidState(feet).isEmpty()
                && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()
                && !ChessPortalFrame.isPortal(level.getBlockState(feet));
    }

    /** {@code /chesspeadoor realm}: sends the entity through (building/finding the realm-side portal). */
    public static boolean sendThrough(Entity entity) {
        if (!(entity.level() instanceof ServerLevel from)) return false;
        TeleportTransition t = portalDestination(from, entity, entity.blockPosition());
        if (t == null) return false;
        entity.teleport(t);
        return true;
    }
}
