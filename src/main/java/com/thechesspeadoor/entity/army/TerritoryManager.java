package com.thechesspeadoor.entity.army;

import com.thechesspeadoor.entity.hostile.BlackSentinelEntity;
import com.thechesspeadoor.entity.piece.AbstractChessPieceEntity;
import com.thechesspeadoor.entity.piece.PieceKind;
import com.thechesspeadoor.registry.ModSounds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * v8 captured territories at runtime (ARCHITECTURE.md §51/§52): capturing (banner, surrender of the black garrison,
 * title + sound), releasing, the garrison, and the per-tick effects (no black pieces / sentinels inside, village golems
 * peaceful to the army, Hero of the Village for the owner near a captured village).
 */
public final class TerritoryManager {
    private TerritoryManager() {}

    public static final int GARRISON_SIZE = 3;
    private static final List<Entity> PURGE = new ArrayList<>();

    public static void init() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (isBlackGarrison(entity) && Territories.get(level.getServer()).find(level, entity.blockPosition()) != null) {
                synchronized (PURGE) { PURGE.add(entity); }
            }
        });
        ServerTickEvents.END_WORLD_TICK.register(TerritoryManager::tick);
    }

    /** Black pieces and sentinels: never spawn or survive inside a captured territory. */
    public static boolean isBlackGarrison(Entity e) {
        return e instanceof AbstractChessPieceEntity a && !a.isPrisoner() || e instanceof BlackSentinelEntity;
    }

    private static void tick(ServerLevel level) {
        if (!PURGE.isEmpty()) {
            List<Entity> list;
            synchronized (PURGE) {
                list = new ArrayList<>(PURGE);
                PURGE.clear();
            }
            for (Entity e : list) if (!e.isRemoved() && e.level() == level) surrender(level, e);
            for (Entity e : list) if (!e.isRemoved() && e.level() != level) synchronized (PURGE) { PURGE.add(e); }
        }
        long t = level.getGameTime();
        if (t % 40 != 7) return;
        Territories data = Territories.get(level.getServer());
        for (Territories.Territory terr : data.all()) {
            if (terr.dimension() != level.dimension() || !level.isLoaded(terr.center())) continue;
            AABB box = AABB.of(terr.box());
            for (Mob m : level.getEntitiesOfClass(Mob.class, box, e -> e.isAlive() && isBlackGarrison(e))) surrender(level, m);
            if (terr.kind() == Territories.Kind.VILLAGE) {
                // golems are not hostile to the owner's army anymore
                for (IronGolem g : level.getEntitiesOfClass(IronGolem.class, box.inflate(16))) {
                    LivingEntity target = g.getTarget();
                    if (target instanceof WhitePieceEntity w && terr.owner().equals(w.ownerUUID())) {
                        g.setTarget(null);
                        g.setLastHurtByMob(null);
                    }
                    if (target instanceof ServerPlayer p && p.getUUID().equals(terr.owner())) g.setTarget(null);
                }
                if (t % 100 == 7) {
                    ServerPlayer owner = level.getServer().getPlayerList().getPlayer(terr.owner());
                    if (owner != null && owner.level() == level && box.inflate(32).contains(owner.position())) {
                        MobEffectInstance cur = owner.getEffect(MobEffects.HERO_OF_THE_VILLAGE);
                        if (cur == null || cur.getDuration() < 200) {
                            owner.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 6200, 0, true, false, true));
                        }
                    }
                }
            }
        }
    }

    /** The black piece surrenders: smoke, removed. */
    private static void surrender(ServerLevel level, Entity e) {
        level.sendParticles(ParticleTypes.LARGE_SMOKE, e.getX(), e.getY() + e.getBbHeight() * 0.5, e.getZ(), 12, 0.3, 0.4, 0.3, 0.02);
        level.sendParticles(ParticleTypes.POOF, e.getX(), e.getY() + 0.5, e.getZ(), 6, 0.3, 0.3, 0.3, 0.02);
        e.discard();
    }

    /** Can {@code box} (a castle / outpost) be captured now: no black piece / sentinel alive inside (loaded)? */
    public static boolean garrisonDefeated(ServerLevel level, BoundingBox box) {
        return level.getEntitiesOfClass(Mob.class, AABB.of(box.inflatedBy(4)), e -> e.isAlive() && isBlackGarrison(e)).isEmpty();
    }

    /**
     * Makes {@code box} a territory of {@code owner}: white banner at the centre, any black garrison inside
     * surrenders, sound {@code territory.capture} and a title for the owner.
     */
    public static Territories.Territory capture(ServerLevel level, UUID owner, Territories.Kind kind, BoundingBox box, String titleKey) {
        BlockPos c = box.getCenter();
        BlockPos banner = placeBanner(level, c.getX(), c.getZ());
        Territories.Territory terr = Territories.get(level.getServer()).add(owner, kind, level.dimension(), box, banner);
        Countries.set(level, box, kind, com.thechesspeadoor.block.CountryFlagBlock.Owner.WHITE); // v9 §62
        for (Mob m : level.getEntitiesOfClass(Mob.class, AABB.of(box.inflatedBy(4)), e -> e.isAlive() && isBlackGarrison(e))) surrender(level, m);
        level.playSound(null, banner, ModSounds.TERRITORY_CAPTURE, SoundSource.PLAYERS, 3.0F, 1.0F);
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(owner);
        if (p != null) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 20));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable(titleKey).withStyle(ChatFormatting.GOLD)));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable(kind.key())
                    .append(" " + c.getX() + " " + c.getZ()).withStyle(ChatFormatting.WHITE)));
            if (p.level() != level) {
                com.thechesspeadoor.util.SoundHelper.playTo(p, ModSounds.TERRITORY_CAPTURE, SoundSource.PLAYERS, p.getX(), p.getY(), p.getZ(), 1.0F, 1.0F);
            }
        }
        return terr;
    }

    private static BlockPos placeBanner(ServerLevel level, int x, int z) {
        BlockPos p = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        if (!level.isLoaded(p)) return p;
        for (int i = 0; i < 4; i++) {
            BlockPos q = p.offset(i % 2, 0, i / 2);
            q = new BlockPos(q.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, q.getX(), q.getZ()), q.getZ());
            if (level.getBlockState(q).canBeReplaced() && level.getBlockState(q.below()).isFaceSturdy(level, q.below(), net.minecraft.core.Direction.UP)) {
                level.setBlock(q, Blocks.WHITE_BANNER.defaultBlockState(), Block.UPDATE_ALL);
                return q;
            }
        }
        return p;
    }

    /** §52: up to 3 pieces (rooks, then pawns, then the others; never the king) stay as the territory's garrison. */
    public static List<WhitePieceEntity> assignGarrison(List<WhitePieceEntity> army, Territories.Territory terr) {
        List<WhitePieceEntity> pool = new ArrayList<>();
        for (WhitePieceEntity p : army) if (!(p instanceof WhiteKingEntity) && p.getKind() != PieceKind.KING && p.isAlive()) pool.add(p);
        pool.sort(Comparator.comparingInt(TerritoryManager::garrisonPreference));
        List<WhitePieceEntity> chosen = new ArrayList<>();
        // keep at least one piece with the king when the army is tiny
        int max = Math.min(GARRISON_SIZE, Math.max(0, pool.size() - 1));
        if (pool.size() == 1) max = 1;
        for (int i = 0; i < pool.size() && chosen.size() < max; i++) {
            WhitePieceEntity p = pool.get(i);
            p.setGarrison(terr);
            chosen.add(p);
        }
        return chosen;
    }

    private static int garrisonPreference(WhitePieceEntity p) {
        return switch (p.getKind()) {
            case ROOK -> 0;
            case PAWN -> 1;
            case KNIGHT -> 2;
            case BISHOP -> 3;
            case QUEEN -> 4;
            case KING -> 9;
        };
    }

    /** Releases a territory of {@code owner}; its loaded garrison comes home. */
    public static boolean release(MinecraftServer server, UUID owner, int id) {
        Territories data = Territories.get(server);
        Territories.Territory t = data.byId(id);
        if (t == null || !t.owner().equals(owner)) return false;
        data.remove(id);
        ServerLevel level = server.getLevel(t.dimension());
        if (level != null) {
            Countries.set(level, t.box(), t.kind(), t.kind() == Territories.Kind.VILLAGE
                    ? com.thechesspeadoor.block.CountryFlagBlock.Owner.GREY : com.thechesspeadoor.block.CountryFlagBlock.Owner.BLACK);
            for (WhitePieceEntity w : level.getEntitiesOfClass(WhitePieceEntity.class, AABB.of(t.box().inflatedBy(32)),
                    w -> w.getGarrisonId() == id)) {
                w.clearGarrison();
            }
        }
        return true;
    }

    /** The owner's territory containing {@code pos}, or null. */
    @Nullable
    public static Territories.Territory ownedAt(ServerLevel level, UUID owner, BlockPos pos) {
        Territories.Territory t = Territories.get(level.getServer()).find(level, pos);
        return t != null && t.owner().equals(owner) ? t : null;
    }
}
