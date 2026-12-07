package com.thechesspeadoor.story;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.config.ModConfig;
import com.thechesspeadoor.entity.boss.BossPhase;
import com.thechesspeadoor.entity.boss.GiantChessMonsterEntity;
import com.thechesspeadoor.extreme.ExtremeMode;
import com.thechesspeadoor.registry.ModEntities;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * v5 the Giant Chess Monster's night (ARCHITECTURE.md §36): on the 12th night of the world (overworld day index 11),
 * once per player per world - and in Extreme Mode again every 12 nights - the boss rises ~20 blocks from each survival
 * player in the overworld, ~30 s after nightfall. That night replaces the player's regular night event (the story stage
 * does not advance). Also {@code /chesspeadoor boss [player]}. Per-player record: a persistent attachment.
 */
public final class BossDirector {
    /** Night 12 = day index 11. */
    public static final long FIRST_BOSS_DAY = 11;
    public static final long EXTREME_PERIOD = 12;
    /** Ticks after nightfall (13000) before it rises. */
    public static final long DELAY_INTO_NIGHT = 600;

    public record BossRecord(long lastBossDay, int count) {
        public static final BossRecord NONE = new BossRecord(-1L, 0);
        public static final Codec<BossRecord> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.optionalFieldOf("last_boss_day", -1L).forGetter(BossRecord::lastBossDay),
                Codec.INT.optionalFieldOf("count", 0).forGetter(BossRecord::count)
        ).apply(i, BossRecord::new));
    }

    public static final AttachmentType<BossRecord> ATTACHMENT = AttachmentRegistry.create(TheChessPeaDoor.id("boss_record"),
            b -> b.persistent(BossRecord.CODEC).copyOnDeath().initializer(() -> BossRecord.NONE));

    /** Live bosses per player (server). */
    private static final Map<UUID, GiantChessMonsterEntity> ACTIVE = new HashMap<>();

    private BossDirector() {}

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(BossDirector::tick);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(s -> ACTIVE.clear());
    }

    public static BossRecord record(ServerPlayer p) {
        BossRecord r = p.getAttached(ATTACHMENT);
        return r == null ? BossRecord.NONE : r;
    }

    /** True while tonight is (or will be) this player's boss night - the regular night event waits. */
    public static boolean isBossNight(ServerPlayer p) {
        GiantChessMonsterEntity b = ACTIVE.get(p.getUUID());
        if (b != null && b.isAlive()) return true;
        ServerLevel ow = p.level().getServer().overworld();
        return bossDue(p, NightDirector.dayIndex(ow), ExtremeMode.isOn(ow));
    }

    private static boolean bossDue(ServerPlayer p, long day, boolean extreme) {
        if (day < FIRST_BOSS_DAY) return false;
        BossRecord r = record(p);
        if (r.lastBossDay() == day) return false;
        if (r.count() == 0) return true;
        return extreme && day - r.lastBossDay() >= EXTREME_PERIOD;
    }

    private static void tick(MinecraftServer srv) {
        if (srv.getTickCount() % 20 != 7) return;
        ACTIVE.values().removeIf(b -> b.isRemoved() || !b.isAlive() && b.getBossPhase() == BossPhase.DYING && b.deathTime > 120);
        if (!ModConfig.get().nightEventsEnabled) return;
        ServerLevel ow = srv.overworld();
        if (!NightDirector.isNight(ow)) return;
        long time = Math.floorMod(ow.getDayTime(), 24000L);
        if (time < NightDirector.NIGHT_START + DELAY_INTO_NIGHT) return;
        long day = NightDirector.dayIndex(ow);
        boolean extreme = ExtremeMode.isOn(ow);
        for (ServerPlayer p : srv.getPlayerList().getPlayers()) {
            if (p.level() != ow || p.isSpectator() || p.isCreative() || !p.isAlive()) continue;
            if (ACTIVE.containsKey(p.getUUID())) continue;
            if (!bossDue(p, day, extreme)) continue;
            // the boss night replaces tonight's regular event (no story progress either way)
            NightDirector.cancelEvent(p.getUUID());
            NightProgress prog = NightProgress.get(p);
            NightProgress.set(p, new NightProgress(prog.stage(), day, -1L, false));
            if (spawnFor(p) != null) {
                p.setAttached(ATTACHMENT, new BossRecord(day, record(p).count() + 1));
            }
        }
    }

    /** Raises the boss ~20 blocks from {@code p} (night 12 or the command). */
    @Nullable
    public static GiantChessMonsterEntity spawnFor(ServerPlayer p) {
        ServerLevel level = p.level();
        Vec3 spot = GiantChessMonsterEntity.findEmergeSpot(level, p, 17.0, 23.0);
        if (spot == null) spot = GiantChessMonsterEntity.findEmergeSpot(level, p, 10.0, 30.0);
        if (spot == null) return null;
        GiantChessMonsterEntity boss = ModEntities.GIANT_CHESS_MONSTER.create(level, EntitySpawnReason.EVENT);
        if (boss == null) return null;
        float yaw = (float) (Math.atan2(p.getZ() - spot.z, p.getX() - spot.x) * (180.0 / Math.PI)) - 90.0F;
        boss.snapTo(spot.x, spot.y, spot.z, yaw, 0.0F);
        boss.setYHeadRot(yaw);
        boss.setYBodyRot(yaw);
        boss.setSummoner(p);
        if (!level.addFreshEntity(boss)) return null;
        GiantChessMonsterEntity old = ACTIVE.put(p.getUUID(), boss);
        if (old != null && old != boss && old.isAlive() && old.getBossPhase() != BossPhase.DYING) {
            // only one per player
            old.discard();
        }
        for (ServerPlayer other : level.players()) {
            if (other.distanceToSqr(boss) < 128 * 128) {
                other.displayClientMessage(Component.translatable("message.thechesspeadoor.boss.rise")
                        .withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC), true);
            }
        }
        return boss;
    }

    public static boolean inOverworld(ServerPlayer p) {
        return p.level().dimension() == Level.OVERWORLD;
    }
}
