package com.thechesspeadoor.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.thechesspeadoor.network.ModPayloads;
import com.thechesspeadoor.registry.ModSounds;
import com.thechesspeadoor.util.SoundHelper;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jetbrains.annotations.Nullable;

/**
 * v6 the Chess Realm's own clock (ARCHITECTURE.md section 41): day 12000 -> night 12000 -> Trian 4800 ticks, persisted
 * in the realm's data storage. The realm level reports {@link #toVanilla(long) the mapped vanilla time of day} from
 * {@code Level#getDayTime} ({@code LevelDayTimeMixin}), so sky light, the timelines / environment attributes, spawning,
 * {@code isDarkOutside}, beds and the vanilla time packets all follow this clock; {@code ServerLevel#setDayTime}
 * ({@code /time}) and the all-asleep skip are redirected here ({@code ServerLevelTimeMixin}). The overworld clock is
 * never touched.
 * <p>Mapping (within one cycle): day [0, 12000) -> vanilla [0, 12000); night [12000, 24000) -> vanilla [12000, 23000)
 * (slightly compressed); Trian [24000, 28800) -> vanilla [23000, 24000) (slow early dawn half-light). Monotonic, so
 * the client's sky never jumps backwards.
 */
public final class RealmClock extends SavedData {
    public static final long DAY = 12000L, NIGHT = 12000L, TRIAN = 4800L;
    public static final long NIGHT_START = DAY;
    public static final long TRIAN_START = DAY + NIGHT;
    public static final long CYCLE = DAY + NIGHT + TRIAN; // 28800
    public static final long VANILLA_TRIAN_START = 23000L;
    /** Fade of the green look, ticks, at both ends of the Trian. */
    public static final long FADE = 600L;
    /** Clock sync interval (ticks). */
    public static final int SYNC_INTERVAL = 20;

    public enum Phase {
        DAY, NIGHT, TRIAN;

        public String key() {
            return "realm.thechesspeadoor.phase." + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final Codec<RealmClock> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.optionalFieldOf("time", 0L).forGetter(c -> c.time)
    ).apply(i, RealmClock::new));

    @SuppressWarnings("DataFlowIssue") // Fabric API accepts a null DataFixTypes for mod data
    public static final SavedDataType<RealmClock> TYPE = new SavedDataType<>("thechesspeadoor_realm_clock",
            RealmClock::new, CODEC, null);

    /** Total realm ticks (cycle count * CYCLE + position in the cycle). */
    private long time;
    /** True when created fresh (no save yet): seeded from the overworld time of day on first use. */
    private boolean fresh;
    @Nullable
    private Phase lastPhase;

    public RealmClock() {
        this.fresh = true;
    }

    private RealmClock(long time) {
        this.time = time;
        this.fresh = false;
    }

    // ------------------------------------------------------------------ pure math (shared with the client)

    public static long inCycle(long realmTime) {
        return Math.floorMod(realmTime, CYCLE);
    }

    public static Phase phaseOf(long realmTime) {
        long t = inCycle(realmTime);
        return t < NIGHT_START ? Phase.DAY : t < TRIAN_START ? Phase.NIGHT : Phase.TRIAN;
    }

    /** Realm clock -> vanilla day time (keeps the cycle count as the vanilla day count). */
    public static long toVanilla(long realmTime) {
        long cycle = Math.floorDiv(realmTime, CYCLE);
        long t = inCycle(realmTime);
        long v;
        if (t < NIGHT_START) v = t;
        else if (t < TRIAN_START) v = NIGHT_START + (t - NIGHT_START) * (VANILLA_TRIAN_START - NIGHT_START) / NIGHT;
        else v = VANILLA_TRIAN_START + (t - TRIAN_START) * (24000L - VANILLA_TRIAN_START) / TRIAN;
        return cycle * 24000L + v;
    }

    /** Inverse of {@link #toVanilla(long)} (for {@code /time set|add}). */
    public static long fromVanilla(long vanilla) {
        long day = Math.floorDiv(vanilla, 24000L);
        long v = Math.floorMod(vanilla, 24000L);
        long t;
        if (v < NIGHT_START) t = v;
        else if (v < VANILLA_TRIAN_START) t = NIGHT_START + Math.ceilDiv((v - NIGHT_START) * NIGHT, VANILLA_TRIAN_START - NIGHT_START);
        else t = TRIAN_START + Math.ceilDiv((v - VANILLA_TRIAN_START) * TRIAN, 24000L - VANILLA_TRIAN_START);
        return day * CYCLE + t;
    }

    /** 0..1 progress through the Trian (0 outside it). */
    public static float trianProgress(double realmTime) {
        double t = realmTime - Math.floor(realmTime / CYCLE) * CYCLE;
        if (t < TRIAN_START) return 0.0F;
        return (float) Math.min(1.0, (t - TRIAN_START) / TRIAN);
    }

    /**
     * 0..1 strength of the Trian look: smooth fade in over the last {@link #FADE} ticks of the night, 1 during the
     * Trian, smooth fade out over the first {@link #FADE} ticks of the day.
     */
    public static float trianBlend(double realmTime) {
        double t = realmTime - Math.floor(realmTime / CYCLE) * CYCLE;
        double x;
        if (t >= TRIAN_START) x = 1.0;
        else if (t >= TRIAN_START - FADE) x = (t - (TRIAN_START - FADE)) / FADE;
        else if (t < FADE) x = 1.0 - t / FADE;
        else x = 0.0;
        x = Math.max(0.0, Math.min(1.0, x));
        return (float) (x * x * (3.0 - 2.0 * x));
    }

    // ------------------------------------------------------------------ instance

    public long time() {
        return time;
    }

    public Phase phase() {
        return phaseOf(time);
    }

    public long vanillaTime() {
        return toVanilla(time);
    }

    public void setTime(long t) {
        this.time = Math.max(0L, t);
        this.fresh = false;
        setDirty();
    }

    /** Start of the next phase boundary used by beds: night -> Trian start, Trian -> next day start. */
    public boolean sleepSkip() {
        long base = time - inCycle(time);
        switch (phase()) {
            case NIGHT -> setTime(base + TRIAN_START);
            case TRIAN -> setTime(base + CYCLE);
            default -> {
                return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ access

    @Nullable
    private static ServerLevel cachedLevel;
    @Nullable
    private static RealmClock cached;

    public static RealmClock get(ServerLevel realm) {
        RealmClock c = cached;
        if (c != null && cachedLevel == realm) return c;
        c = realm.getDataStorage().computeIfAbsent(TYPE);
        if (c.fresh) {
            // first use in this world: continue from the overworld's time of day so nothing jumps
            long ow = Math.floorMod(realm.getServer().overworld().getDayTime(), 24000L);
            c.setTime(fromVanilla(ow));
        }
        cachedLevel = realm;
        cached = c;
        return c;
    }

    /** v7: true while the realm clock is in its Trian (updated every realm tick; read by the chunk generator's spawn lists). */
    private static volatile boolean trianActive;

    /** v7: is the Chess Realm currently in its Trian? (server side; false before the realm ticked) */
    public static boolean trianActive() {
        return trianActive;
    }

    /** v7: is {@code level} the Chess Realm and in its Trian right now? */
    public static boolean isTrian(net.minecraft.world.level.Level level) {
        return level instanceof ServerLevel sl && ChessRealm.isRealm(sl) && get(sl).phase() == Phase.TRIAN;
    }

    @Nullable
    public static ServerLevel realm(net.minecraft.server.MinecraftServer server) {
        return server.getLevel(ChessRealm.REALM);
    }

    // ------------------------------------------------------------------ ticking & sync

    public static void init() {
        ServerTickEvents.END_WORLD_TICK.register(level -> {
            if (ChessRealm.isRealm(level)) tick(level);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            cached = null;
            cachedLevel = null;
            trianActive = false;
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sync(handler.getPlayer()));
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> sync(player));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> sync(newPlayer));
    }

    private static boolean advancing(ServerLevel level) {
        return level.getGameRules().get(GameRules.ADVANCE_TIME);
    }

    private static void tick(ServerLevel level) {
        RealmClock clock = get(level);
        if (level.tickRateManager().runsNormally() && advancing(level)) {
            clock.time++;
            clock.setDirty();
        }
        Phase phase = clock.phase();
        trianActive = phase == Phase.TRIAN;
        boolean changed = clock.lastPhase != null && clock.lastPhase != phase;
        if (changed) TrianLife.onPhaseChange(level, clock.lastPhase, phase);
        if (changed && phase == Phase.TRIAN) {
            for (ServerPlayer p : level.players()) {
                SoundHelper.playTo(p, ModSounds.TRIAN_BEGIN, SoundSource.AMBIENT, p.getX(), p.getY(), p.getZ(), 1.0F, 1.0F);
                p.displayClientMessage(Component.translatable("realm.thechesspeadoor.trian.begin")
                        .withStyle(ChatFormatting.GREEN, ChatFormatting.ITALIC), true);
            }
        }
        clock.lastPhase = phase;
        if (changed || level.getGameTime() % SYNC_INTERVAL == 0) {
            for (ServerPlayer p : level.players()) sync(p, level, clock);
        }
    }

    /** Called (via the mixin) when everyone in the realm slept long enough. */
    public static void onAllSlept(ServerLevel level) {
        RealmClock clock = get(level);
        Phase before = clock.phase();
        if (!clock.sleepSkip()) return;
        String key = before == Phase.NIGHT ? "realm.thechesspeadoor.sleep.into_trian" : "realm.thechesspeadoor.sleep.into_day";
        for (ServerPlayer p : level.players()) {
            p.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.GREEN), true);
        }
        syncAll(level);
    }

    /** Sends the realm clock to {@code p} (outside the realm: a reset). */
    public static void sync(ServerPlayer p) {
        ServerLevel level = p.level();
        if (ChessRealm.isRealm(level)) {
            sync(p, level, get(level));
        } else {
            ServerPlayNetworking.send(p, new ModPayloads.RealmTime(false, 0L, false));
        }
    }

    private static void sync(ServerPlayer p, ServerLevel level, RealmClock clock) {
        ServerPlayNetworking.send(p, new ModPayloads.RealmTime(true, clock.time, advancing(level)));
    }

    /** Pushes the realm clock to every player in the realm right away (after a command / time change). */
    public static void syncAll(ServerLevel realm) {
        RealmClock clock = get(realm);
        for (ServerPlayer p : realm.players()) sync(p, realm, clock);
    }
}
