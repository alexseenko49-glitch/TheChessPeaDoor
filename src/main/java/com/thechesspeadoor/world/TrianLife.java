package com.thechesspeadoor.world;

import com.thechesspeadoor.block.ChessBerryBushBlock;
import com.thechesspeadoor.entity.creature.TrigonEntity;
import com.thechesspeadoor.entity.hostile.TrianHunterEntity;
import com.thechesspeadoor.registry.ModEntities;
import com.thechesspeadoor.registry.ModParticles;
import com.thechesspeadoor.registry.ModSounds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * v7 "Trian gets its own life" (ARCHITECTURE.md section 43).
 * <ul>
 *   <li><b>Spawns</b>: the realm's chunk generator ({@code ChessboardChunkGenerator#getMobsAt}) asks {@link #trianMobs} while
 *       the realm is in its Trian: CREATURE/MONSTER/AMBIENT lists are replaced by white pieces / trian hunters / trigons,
 *       every other category is empty. Vanilla's {@code NaturalSpawner} does the rest (caps, placement rules).</li>
 *   <li><b>Dissolve</b>: trigons and trian hunters dissolve on their own tick once the realm is no longer in its Trian
 *       ({@link #shouldDissolve}); {@link #onPhaseChange} plays the sound for everyone at the end.</li>
 *   <li><b>Trian bloom</b>: crops, saplings, berry bushes near realm players get 3 extra random ticks per section-tick
 *       (x4 growth) during the Trian.</li>
 * </ul>
 */
public final class TrianLife {
    private TrianLife() {}

    public static final DustParticleOptions GREEN_DUST = new DustParticleOptions(0x3CFF6E, 1.2F);

    private static final WeightedList<MobSpawnSettings.SpawnerData> TRIAN_MONSTERS = WeightedList.<MobSpawnSettings.SpawnerData>builder()
            .add(new MobSpawnSettings.SpawnerData(ModEntities.TRIAN_HUNTER, 1, 2), 10).build();
    private static final WeightedList<MobSpawnSettings.SpawnerData> TRIAN_AMBIENT = WeightedList.<MobSpawnSettings.SpawnerData>builder()
            .add(new MobSpawnSettings.SpawnerData(ModEntities.TRIGON, 1, 3), 10).build();
    /** During the Trian the white pieces "come out" (more often than in the day lists). */
    private static final WeightedList<MobSpawnSettings.SpawnerData> TRIAN_CREATURES = WeightedList.<MobSpawnSettings.SpawnerData>builder()
            .add(new MobSpawnSettings.SpawnerData(ModEntities.WHITE_PAWN, 1, 2), 14)
            .add(new MobSpawnSettings.SpawnerData(ModEntities.WHITE_KNIGHT, 1, 1), 7)
            .add(new MobSpawnSettings.SpawnerData(ModEntities.WHITE_BISHOP, 1, 1), 7)
            .add(new MobSpawnSettings.SpawnerData(ModEntities.WHITE_ROOK, 1, 1), 5)
            .add(new MobSpawnSettings.SpawnerData(ModEntities.WHITE_QUEEN, 1, 1), 2)
            .add(new MobSpawnSettings.SpawnerData(ModEntities.WHITE_KING, 1, 1), 1)
            .build();
    private static final WeightedList<MobSpawnSettings.SpawnerData> NONE = WeightedList.of();

    /** The Trian spawn list for {@code category} (never null). */
    public static WeightedList<MobSpawnSettings.SpawnerData> trianMobs(MobCategory category) {
        return switch (category) {
            case MONSTER -> TRIAN_MONSTERS;
            case AMBIENT -> TRIAN_AMBIENT;
            case CREATURE -> TRIAN_CREATURES;
            default -> NONE;
        };
    }

    public static void init() {
        ServerTickEvents.END_WORLD_TICK.register(level -> {
            if (ChessRealm.isRealm(level) && RealmClock.trianActive() && level.tickRateManager().runsNormally()) bloom(level);
        });
    }

    /** Trigons / trian hunters dissolve in the realm outside the Trian (spawn eggs elsewhere keep them). */
    public static boolean shouldDissolve(Entity e) {
        return e.level() instanceof ServerLevel sl && ChessRealm.isRealm(sl) && RealmClock.get(sl).phase() != RealmClock.Phase.TRIAN;
    }

    /** Green motes + the dissolve sound, then the entity is removed by the caller. */
    public static void dissolveEffect(ServerLevel level, Entity e) {
        level.sendParticles(GREEN_DUST, e.getX(), e.getY() + e.getBbHeight() * 0.5, e.getZ(), 24,
                e.getBbWidth() * 0.6, e.getBbHeight() * 0.5, e.getBbWidth() * 0.6, 0.02);
        level.sendParticles(ModParticles.VOID_MOTE, e.getX(), e.getY() + e.getBbHeight() * 0.5, e.getZ(), 6, 0.3, 0.3, 0.3, 0.01);
    }

    static void onPhaseChange(ServerLevel level, @Nullable RealmClock.Phase before, RealmClock.Phase now) {
        if (before == RealmClock.Phase.TRIAN && now != RealmClock.Phase.TRIAN) {
            // Creatures in loaded but non-ticking chunks would otherwise linger until they tick again.
            java.util.List<Entity> leftovers = new java.util.ArrayList<>();
            for (Entity e : level.getAllEntities()) {
                if ((e instanceof TrigonEntity || e instanceof TrianHunterEntity) && !level.isPositionEntityTicking(e.blockPosition())) {
                    leftovers.add(e);
                }
            }
            for (Entity e : leftovers) e.discard();
            for (ServerPlayer p : level.players()) {
                boolean near = !level.getEntitiesOfClass(Entity.class, p.getBoundingBox().inflate(48.0),
                        e -> e instanceof TrigonEntity || e instanceof TrianHunterEntity).isEmpty();
                if (near) {
                    level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.TRIGON_DISSOLVE, SoundSource.AMBIENT, 1.0F, 1.0F);
                }
            }
        }
    }

    // ------------------------------------------------------------------ Trian bloom

    /** Extra random ticks per player per tick: 32 sections x 3 = vanilla's rate x3 more (with vanilla: x4). */
    private static final int BLOOM_TICKS = 96;

    private static void bloom(ServerLevel level) {
        RandomSource r = level.random;
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) continue;
            BlockPos c = p.blockPosition();
            for (int i = 0; i < BLOOM_TICKS; i++) {
                BlockPos pos = c.offset(r.nextInt(64) - 32, r.nextInt(32) - 16, r.nextInt(64) - 32);
                if (!level.isLoaded(pos)) continue;
                BlockState s = level.getBlockState(pos);
                if (!s.isRandomlyTicking()) continue;
                if (isBloomable(s)) s.randomTick(level, pos, r);
            }
        }
    }

    public static boolean isBloomable(BlockState s) {
        return s.getBlock() instanceof CropBlock || s.getBlock() instanceof SaplingBlock || s.getBlock() instanceof ChessBerryBushBlock
                || s.is(BlockTags.CROPS) || s.is(BlockTags.SAPLINGS)
                || (s.getBlock() instanceof BonemealableBlock && s.is(BlockTags.BEE_GROWABLES));
    }
}
