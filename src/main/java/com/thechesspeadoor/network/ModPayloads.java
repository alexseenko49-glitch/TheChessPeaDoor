package com.thechesspeadoor.network;

import com.thechesspeadoor.TheChessPeaDoor;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.ArrayList;
import java.util.List;

/**
 * All custom payloads of the mod (ARCHITECTURE.md section 8). Registered on both sides in
 * {@link #register()} (called from the common initializer).
 */
public final class ModPayloads {
    private ModPayloads() {}

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> payloadType(String path) {
        return new CustomPacketPayload.Type<>(TheChessPeaDoor.id(path));
    }

    static void writeMoves(FriendlyByteBuf buf, List<String> moves) {
        buf.writeVarInt(moves.size());
        for (String m : moves) buf.writeUtf(m, 8);
    }

    static List<String> readMoves(FriendlyByteBuf buf) {
        int n = buf.readVarInt();
        if (n < 0 || n > 4096) throw new IllegalArgumentException("Too many chess moves: " + n);
        List<String> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) out.add(buf.readUtf(8));
        return out;
    }

    // ------------------------------------------------------------------ S2C

    /** Opens the chess screen on the client with the full game state. */
    public record ChessOpen(int gameId, String startFen, List<String> moves, boolean thinking) implements CustomPacketPayload {
        public static final Type<ChessOpen> TYPE = payloadType("chess_open");
        public static final StreamCodec<FriendlyByteBuf, ChessOpen> CODEC = CustomPacketPayload.codec(ChessOpen::write, ChessOpen::new);

        private ChessOpen(FriendlyByteBuf buf) {
            this(buf.readVarInt(), buf.readUtf(128), readMoves(buf), buf.readBoolean());
        }

        private void write(FriendlyByteBuf buf) {
            buf.writeVarInt(gameId);
            buf.writeUtf(startFen, 128);
            writeMoves(buf, moves);
            buf.writeBoolean(thinking);
        }

        @Override
        public Type<ChessOpen> type() {
            return TYPE;
        }
    }

    /** Game state update (full move list; the client replays it). */
    public record ChessUpdate(int gameId, List<String> moves, boolean thinking) implements CustomPacketPayload {
        public static final Type<ChessUpdate> TYPE = payloadType("chess_update");
        public static final StreamCodec<FriendlyByteBuf, ChessUpdate> CODEC = CustomPacketPayload.codec(ChessUpdate::write, ChessUpdate::new);

        private ChessUpdate(FriendlyByteBuf buf) {
            this(buf.readVarInt(), readMoves(buf), buf.readBoolean());
        }

        private void write(FriendlyByteBuf buf) {
            buf.writeVarInt(gameId);
            writeMoves(buf, moves);
            buf.writeBoolean(thinking);
        }

        @Override
        public Type<ChessUpdate> type() {
            return TYPE;
        }
    }

    /**
     * The game ended (or was aborted). {@code outcome}: 0 aborted, 1 player won, 2 player lost, 3 draw.
     * {@code reasonKey} is a translation key describing why.
     */
    public record ChessClose(int gameId, int outcome, String reasonKey) implements CustomPacketPayload {
        public static final int ABORTED = 0, WIN = 1, LOSS = 2, DRAW = 3;
        public static final Type<ChessClose> TYPE = payloadType("chess_close");
        public static final StreamCodec<FriendlyByteBuf, ChessClose> CODEC = CustomPacketPayload.codec(ChessClose::write, ChessClose::new);

        private ChessClose(FriendlyByteBuf buf) {
            this(buf.readVarInt(), buf.readVarInt(), buf.readUtf(256));
        }

        private void write(FriendlyByteBuf buf) {
            buf.writeVarInt(gameId);
            buf.writeVarInt(outcome);
            buf.writeUtf(reasonKey, 256);
        }

        @Override
        public Type<ChessClose> type() {
            return TYPE;
        }
    }

    /** Horror HUD state for {@code ClientHorrorState}. */
    public record HorrorState(int night, boolean beingHunted, boolean inChess, float targetIntensity, boolean flash)
            implements CustomPacketPayload {
        public static final Type<HorrorState> TYPE = payloadType("horror_state");
        public static final StreamCodec<FriendlyByteBuf, HorrorState> CODEC = CustomPacketPayload.codec(HorrorState::write, HorrorState::new);

        private HorrorState(FriendlyByteBuf buf) {
            this(buf.readVarInt(), buf.readBoolean(), buf.readBoolean(), buf.readFloat(), buf.readBoolean());
        }

        private void write(FriendlyByteBuf buf) {
            buf.writeVarInt(night);
            buf.writeBoolean(beingHunted);
            buf.writeBoolean(inChess);
            buf.writeFloat(targetIntensity);
            buf.writeBoolean(flash);
        }

        @Override
        public Type<HorrorState> type() {
            return TYPE;
        }
    }

    /** Starts ({@code play}) or stops the night-3 track with a fade of {@code fadeTicks}. */
    public record Music(boolean play, int fadeTicks) implements CustomPacketPayload {
        public static final Type<Music> TYPE = payloadType("music");
        public static final StreamCodec<FriendlyByteBuf, Music> CODEC = CustomPacketPayload.codec(Music::write, Music::new);

        private Music(FriendlyByteBuf buf) {
            this(buf.readBoolean(), buf.readVarInt());
        }

        private void write(FriendlyByteBuf buf) {
            buf.writeBoolean(play);
            buf.writeVarInt(fadeTicks);
        }

        @Override
        public Type<Music> type() {
            return TYPE;
        }
    }

    /**
     * The grade of the move at {@code ply} (0 = White's first move) of game {@code gameId} ({@code MoveGrade} ordinal).
     * v3 {@code variant}: the sacrificed piece type (0 pawn .. 4 queen) for SACRIFICE, the check streak for CHECKWAVE,
     * otherwise 0.
     */
    public record ChessGrade(int gameId, int ply, int grade, int variant) implements CustomPacketPayload {
        public static final Type<ChessGrade> TYPE = payloadType("chess_grade");
        public static final StreamCodec<FriendlyByteBuf, ChessGrade> CODEC = CustomPacketPayload.codec(ChessGrade::write, ChessGrade::new);

        public ChessGrade(int gameId, int ply, int grade) {
            this(gameId, ply, grade, 0);
        }

        private ChessGrade(FriendlyByteBuf buf) {
            this(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
        }

        private void write(FriendlyByteBuf buf) {
            buf.writeVarInt(gameId);
            buf.writeVarInt(ply);
            buf.writeVarInt(grade);
            buf.writeVarInt(variant);
        }

        @Override
        public Type<ChessGrade> type() {
            return TYPE;
        }
    }

    /** v3: starts ({@code play}) or stops the EXTREME_BRILLIANT music loop of chess game {@code gameId}. */
    public record GradeMusic(int gameId, boolean play) implements CustomPacketPayload {
        public static final Type<GradeMusic> TYPE = payloadType("grade_music");
        public static final StreamCodec<FriendlyByteBuf, GradeMusic> CODEC = CustomPacketPayload.codec(GradeMusic::write, GradeMusic::new);

        private GradeMusic(FriendlyByteBuf buf) {
            this(buf.readVarInt(), buf.readBoolean());
        }

        private void write(FriendlyByteBuf buf) {
            buf.writeVarInt(gameId);
            buf.writeBoolean(play);
        }

        @Override
        public Type<GradeMusic> type() {
            return TYPE;
        }
    }

    /** v2: opens the keypad GUI of the lab keypad at {@code pos}; {@code lockedTicks} &gt; 0 while in alarm lockout. */
    public record KeypadOpen(BlockPos pos, int lockedTicks, boolean solved) implements CustomPacketPayload {
        public static final Type<KeypadOpen> TYPE = payloadType("keypad_open");
        public static final StreamCodec<FriendlyByteBuf, KeypadOpen> CODEC = CustomPacketPayload.codec(KeypadOpen::write, KeypadOpen::new);

        private KeypadOpen(FriendlyByteBuf buf) {
            this(buf.readBlockPos(), buf.readVarInt(), buf.readBoolean());
        }

        private void write(FriendlyByteBuf buf) {
            buf.writeBlockPos(pos);
            buf.writeVarInt(lockedTicks);
            buf.writeBoolean(solved);
        }

        @Override
        public Type<KeypadOpen> type() {
            return TYPE;
        }
    }

    /** v2: result of a keypad code: 0 = wrong (alarm, {@code lockedTicks} lockout), 1 = accepted, 2 = still locked. */
    public record KeypadResult(BlockPos pos, int result, int lockedTicks) implements CustomPacketPayload {
        public static final int WRONG = 0, ACCEPTED = 1, LOCKED = 2;
        public static final Type<KeypadResult> TYPE = payloadType("keypad_result");
        public static final StreamCodec<FriendlyByteBuf, KeypadResult> CODEC = CustomPacketPayload.codec(KeypadResult::write, KeypadResult::new);

        private KeypadResult(FriendlyByteBuf buf) {
            this(buf.readBlockPos(), buf.readVarInt(), buf.readVarInt());
        }

        private void write(FriendlyByteBuf buf) {
            buf.writeBlockPos(pos);
            buf.writeVarInt(result);
            buf.writeVarInt(lockedTicks);
        }

        @Override
        public Type<KeypadResult> type() {
            return TYPE;
        }
    }

    // ------------------------------------------------------------------ C2S

    /** v2: the code typed into the lab keypad at {@code pos} (validated on the server). */
    public record KeypadCode(BlockPos pos, String code) implements CustomPacketPayload {
        public static final Type<KeypadCode> TYPE = payloadType("keypad_code");
        public static final StreamCodec<FriendlyByteBuf, KeypadCode> CODEC = CustomPacketPayload.codec(KeypadCode::write, KeypadCode::new);

        private KeypadCode(FriendlyByteBuf buf) {
            this(buf.readBlockPos(), buf.readUtf(16));
        }

        private void write(FriendlyByteBuf buf) {
            buf.writeBlockPos(pos);
            buf.writeUtf(code, 16);
        }

        @Override
        public Type<KeypadCode> type() {
            return TYPE;
        }
    }

    public record ChessMove(int gameId, String uci) implements CustomPacketPayload {
        public static final Type<ChessMove> TYPE = payloadType("chess_move");
        public static final StreamCodec<FriendlyByteBuf, ChessMove> CODEC = CustomPacketPayload.codec(ChessMove::write, ChessMove::new);

        private ChessMove(FriendlyByteBuf buf) {
            this(buf.readVarInt(), buf.readUtf(8));
        }

        private void write(FriendlyByteBuf buf) {
            buf.writeVarInt(gameId);
            buf.writeUtf(uci, 8);
        }

        @Override
        public Type<ChessMove> type() {
            return TYPE;
        }
    }

    public record ChessResign(int gameId) implements CustomPacketPayload {
        public static final Type<ChessResign> TYPE = payloadType("chess_resign");
        public static final StreamCodec<FriendlyByteBuf, ChessResign> CODEC = CustomPacketPayload.codec(ChessResign::write, ChessResign::new);

        private ChessResign(FriendlyByteBuf buf) {
            this(buf.readVarInt());
        }

        private void write(FriendlyByteBuf buf) {
            buf.writeVarInt(gameId);
        }

        @Override
        public Type<ChessResign> type() {
            return TYPE;
        }
    }

    /** v5: camera shake ({@code strength} 0..1, decays over {@code ticks}) - boss slams/roars/emerging. */
    public record Shake(float strength, int ticks) implements CustomPacketPayload {
        public static final Type<Shake> TYPE = payloadType("shake");
        public static final StreamCodec<FriendlyByteBuf, Shake> CODEC = CustomPacketPayload.codec(Shake::write, Shake::new);

        private Shake(FriendlyByteBuf buf) {
            this(buf.readFloat(), buf.readVarInt());
        }

        private void write(FriendlyByteBuf buf) {
            buf.writeFloat(strength);
            buf.writeVarInt(ticks);
        }

        @Override
        public Type<Shake> type() {
            return TYPE;
        }
    }

    /** v5: Extreme Mode join title ({@code extreme.sting} + red title), sent once on join when the game rule is on. */
    public record ExtremeTitle(boolean on) implements CustomPacketPayload {
        public static final Type<ExtremeTitle> TYPE = payloadType("extreme_title");
        public static final StreamCodec<FriendlyByteBuf, ExtremeTitle> CODEC = CustomPacketPayload.codec(ExtremeTitle::write, ExtremeTitle::new);

        private ExtremeTitle(FriendlyByteBuf buf) {
            this(buf.readBoolean());
        }

        private void write(FriendlyByteBuf buf) {
            buf.writeBoolean(on);
        }

        @Override
        public Type<ExtremeTitle> type() {
            return TYPE;
        }
    }

    /**
     * v6 the Chess Realm clock ({@code world.RealmClock}): {@code inRealm} false = the player is outside the realm (the
     * client resets {@code RealmSkyState}); {@code advancing} = the advance_time game rule (client extrapolates).
     */
    public record RealmTime(boolean inRealm, long realmTime, boolean advancing) implements CustomPacketPayload {
        public static final Type<RealmTime> TYPE = payloadType("realm_time");
        public static final StreamCodec<FriendlyByteBuf, RealmTime> CODEC = CustomPacketPayload.codec(RealmTime::write, RealmTime::new);

        private RealmTime(FriendlyByteBuf buf) {
            this(buf.readBoolean(), buf.readVarLong(), buf.readBoolean());
        }

        private void write(FriendlyByteBuf buf) {
            buf.writeBoolean(inRealm);
            buf.writeVarLong(realmTime);
            buf.writeBoolean(advancing);
        }

        @Override
        public Type<RealmTime> type() {
            return TYPE;
        }
    }

    // ------------------------------------------------------------------ v7 army (§47)

    /**
     * C2S: an order from the Army Command screen. {@code order} = {@link #REFRESH}, an ArmyOrder ordinal,
     * {@link #CANCEL}, v8 {@link #DELIVERY} (target 1 = to the player, 0 = into the chest) or {@link #RELEASE} (target =
     * territory id). RAID {@code target}: bit 0 = village (else nearest Black castle/outpost), v8 bit 1
     * ({@link #CAPTURE_BIT}) = capture instead of loot.
     */
    public record ArmyCommand(int kingId, int order, int target) implements CustomPacketPayload {
        public static final int REFRESH = -1, CANCEL = 100, DELIVERY = 101, RELEASE = 102, CAPTURE_BIT = 2;
        public static final Type<ArmyCommand> TYPE = payloadType("army_command");
        public static final StreamCodec<FriendlyByteBuf, ArmyCommand> CODEC = CustomPacketPayload.codec(ArmyCommand::write, ArmyCommand::new);

        private ArmyCommand(FriendlyByteBuf buf) {
            this(buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
        }

        private void write(FriendlyByteBuf buf) {
            buf.writeVarInt(kingId);
            buf.writeVarInt(order);
            buf.writeVarInt(target);
        }

        @Override
        public Type<ArmyCommand> type() {
            return TYPE;
        }
    }

    /**
     * S2C: army overview for the Army Command screen ({@code open} = open the screen). {@code counts} per PieceKind
     * ordinal; {@code raidPhase} -1 = no raid, else ArmyRaid.Phase ordinal; {@code raidDistance} blocks to the target.
     */
    public record ArmyStatus(int kingId, boolean open, int[] counts, int pickaxes, int swords, int order, boolean hasBase,
                             BlockPos base, int raidPhase, int raidTarget, int raidSurvivors, int raidDistance, int miners,
                             boolean realm, int baseRadius, boolean deliverToPlayer, boolean hasFlag, BlockPos flag,
                             boolean raidCapture, int territoryTotal, List<TerritoryEntry> territories) implements CustomPacketPayload {
        public static final Type<ArmyStatus> TYPE = payloadType("army_status");
        public static final StreamCodec<FriendlyByteBuf, ArmyStatus> CODEC = CustomPacketPayload.codec(ArmyStatus::write, ArmyStatus::new);

        private ArmyStatus(FriendlyByteBuf buf) {
            this(buf.readVarInt(), buf.readBoolean(), readCounts(buf), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readBoolean(), buf.readBlockPos(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readVarInt(), buf.readBoolean(), buf.readVarInt(), buf.readBoolean(), buf.readBoolean(), buf.readBlockPos(),
                    buf.readBoolean(), buf.readVarInt(), buf.readList(TerritoryEntry::read));
        }

        private static int[] readCounts(FriendlyByteBuf buf) {
            int[] c = new int[6];
            for (int i = 0; i < 6; i++) c[i] = buf.readVarInt();
            return c;
        }

        private void write(FriendlyByteBuf buf) {
            buf.writeVarInt(kingId);
            buf.writeBoolean(open);
            for (int i = 0; i < 6; i++) buf.writeVarInt(i < counts.length ? counts[i] : 0);
            buf.writeVarInt(pickaxes);
            buf.writeVarInt(swords);
            buf.writeVarInt(order);
            buf.writeBoolean(hasBase);
            buf.writeBlockPos(base);
            buf.writeVarInt(raidPhase);
            buf.writeVarInt(raidTarget);
            buf.writeVarInt(raidSurvivors);
            buf.writeVarInt(raidDistance);
            buf.writeVarInt(miners);
            buf.writeBoolean(realm);
            buf.writeVarInt(baseRadius);
            buf.writeBoolean(deliverToPlayer);
            buf.writeBoolean(hasFlag);
            buf.writeBlockPos(flag);
            buf.writeBoolean(raidCapture);
            buf.writeVarInt(territoryTotal);
            buf.writeCollection(territories, (b, t) -> t.write(b));
        }

        public int total() {
            int t = 0;
            for (int c : counts) t += c;
            return t;
        }

        @Override
        public Type<ArmyStatus> type() {
            return TYPE;
        }
    }

    /** v8 territory line of the army menu (§52): id, Territories.Kind ordinal, centre. */
    public record TerritoryEntry(int id, int kind, BlockPos pos) {
        static TerritoryEntry read(FriendlyByteBuf buf) {
            return new TerritoryEntry(buf.readVarInt(), buf.readVarInt(), buf.readBlockPos());
        }

        void write(FriendlyByteBuf buf) {
            buf.writeVarInt(id);
            buf.writeVarInt(kind);
            buf.writeBlockPos(pos);
        }
    }

    // ------------------------------------------------------------------ v8 bases (§51)

    /** C2S: a button of the Black Crown's Base Command screen for the spot {@code pos}. */
    public record BaseCommand(BlockPos pos, int action, int count) implements CustomPacketPayload {
        public static final int REFRESH = -1, CLAIM = 0, REBUILD = 1, HOUSE = 2, STOP = 3, EXTEND = 4;
        public static final Type<BaseCommand> TYPE = payloadType("base_command");
        public static final StreamCodec<FriendlyByteBuf, BaseCommand> CODEC = CustomPacketPayload.codec(BaseCommand::write, BaseCommand::new);

        private BaseCommand(FriendlyByteBuf buf) {
            this(buf.readBlockPos(), buf.readVarInt(), buf.readVarInt());
        }

        private void write(FriendlyByteBuf buf) {
            buf.writeBlockPos(pos);
            buf.writeVarInt(action);
            buf.writeVarInt(count);
        }

        @Override
        public Type<BaseCommand> type() {
            return TYPE;
        }
    }

    /**
     * S2C: state of the base at / around {@code pos} for the Base Command screen ({@code open} = open it).
     * {@code territoryKind} = Territories.Kind ordinal of the owner's territory at the spot (-1 none);
     * {@code capturable} = a defeated castle/outpost (claiming captures it); {@code waiting} = translation key or "".
     */
    public record BaseStatus(BlockPos pos, boolean open, boolean hasKing, boolean hasBase, BlockPos base, boolean isThisBase,
                             int territoryKind, boolean capturable, boolean canRebuild, boolean rebuilding, int whiteHave,
                             int whiteNeeded, int planks, int glass, int beds, int progress, int builders, int housesQueued,
                             int housesBuilt, boolean houseActive, String waiting) implements CustomPacketPayload {
        public static final Type<BaseStatus> TYPE = payloadType("base_status");
        public static final StreamCodec<FriendlyByteBuf, BaseStatus> CODEC = CustomPacketPayload.codec(BaseStatus::write, BaseStatus::new);

        private BaseStatus(FriendlyByteBuf buf) {
            this(buf.readBlockPos(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readBlockPos(), buf.readBoolean(),
                    buf.readVarInt(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt(),
                    buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readVarInt(), buf.readBoolean(), buf.readUtf(256));
        }

        private void write(FriendlyByteBuf buf) {
            buf.writeBlockPos(pos);
            buf.writeBoolean(open);
            buf.writeBoolean(hasKing);
            buf.writeBoolean(hasBase);
            buf.writeBlockPos(base);
            buf.writeBoolean(isThisBase);
            buf.writeVarInt(territoryKind);
            buf.writeBoolean(capturable);
            buf.writeBoolean(canRebuild);
            buf.writeBoolean(rebuilding);
            buf.writeVarInt(whiteHave);
            buf.writeVarInt(whiteNeeded);
            buf.writeVarInt(planks);
            buf.writeVarInt(glass);
            buf.writeVarInt(beds);
            buf.writeVarInt(progress);
            buf.writeVarInt(builders);
            buf.writeVarInt(housesQueued);
            buf.writeVarInt(housesBuilt);
            buf.writeBoolean(houseActive);
            buf.writeUtf(waiting, 256);
        }

        @Override
        public Type<BaseStatus> type() {
            return TYPE;
        }
    }

    // ------------------------------------------------------------------ v9 King menu pages (§59–§62)

    /**
     * C2S: a click in the White King menu pages. {@code action}: {@link #OPEN_ARMY} (back to the army page),
     * {@link #PAGE} (arg = page, opens it), {@link #ROOM_SELECT} / {@link #ROOM_CLEAR} (entity = the member),
     * {@link #UPGRADE} (entity), {@link #CITY_BUILD}, {@link #CITY_UPGRADE} (arg = upgrade id), {@link #NEGOTIATE}.
     */
    public record KingAction(int kingId, int action, int entity, int arg) implements CustomPacketPayload {
        public static final int OPEN_ARMY = 0, PAGE = 1, ROOM_SELECT = 2, UPGRADE = 3, CITY_BUILD = 4, CITY_UPGRADE = 5, NEGOTIATE = 6,
                ROOM_CLEAR = 7;
        public static final int PAGE_ARMY = 0, PAGE_ROOMS = 1, PAGE_INTELLECT = 2, PAGE_MAP = 3, PAGE_CITY = 4;
        public static final Type<KingAction> TYPE = payloadType("king_action");
        public static final StreamCodec<FriendlyByteBuf, KingAction> CODEC = CustomPacketPayload.codec(KingAction::write, KingAction::new);

        private KingAction(FriendlyByteBuf buf) {
            this(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
        }

        private void write(FriendlyByteBuf buf) {
            buf.writeVarInt(kingId);
            buf.writeVarInt(action);
            buf.writeVarInt(entity);
            buf.writeVarInt(arg);
        }

        @Override
        public Type<KingAction> type() {
            return TYPE;
        }
    }

    /** One army member line of the King menu pages. */
    public record MemberEntry(int entityId, int kind, String shortId, int intellect, boolean hasRoom, boolean canUpgrade, boolean sleeping) {
        static MemberEntry read(FriendlyByteBuf buf) {
            return new MemberEntry(buf.readVarInt(), buf.readVarInt(), buf.readUtf(16), buf.readVarInt(), buf.readBoolean(), buf.readBoolean(),
                    buf.readBoolean());
        }

        void write(FriendlyByteBuf buf) {
            buf.writeVarInt(entityId);
            buf.writeVarInt(kind);
            buf.writeUtf(shortId, 16);
            buf.writeVarInt(intellect);
            buf.writeBoolean(hasRoom);
            buf.writeBoolean(canUpgrade);
            buf.writeBoolean(sleeping);
        }
    }

    /** A map marker: pixel (0..127) and type: 0 own territory, 1 black country, 2 grey (village), 3 the king, 4 own city. */
    public record MapMarker(int x, int z, int type) {
        static MapMarker read(FriendlyByteBuf buf) {
            return new MapMarker(buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
        }

        void write(FriendlyByteBuf buf) {
            buf.writeVarInt(x);
            buf.writeVarInt(z);
            buf.writeVarInt(type);
        }
    }

    /**
     * S2C: data of a King menu page ({@code open} = open/replace the screen). {@code map} = 128×128 packed MapColor ids
     * (only for the map page, else empty), {@code mapScale} = blocks per pixel. City: {@code cityState} 0 none / 1 building
     * / 2 built, {@code cityProgress} %, {@code upgrades} (houses, forge, farms, guards), {@code best} = highest
     * intellect in the army, {@code note} = a translation key or "".
     */
    public record KingPage(int kingId, int page, boolean open, List<MemberEntry> members, byte[] map, int mapScale, List<MapMarker> markers,
                           int cityState, int cityProgress, int[] upgrades, int best, int peaceDays, String note) implements CustomPacketPayload {
        public static final Type<KingPage> TYPE = payloadType("king_page");
        public static final StreamCodec<FriendlyByteBuf, KingPage> CODEC = CustomPacketPayload.codec(KingPage::write, KingPage::new);

        private KingPage(FriendlyByteBuf buf) {
            this(buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readList(MemberEntry::read), buf.readByteArray(16384),
                    buf.readVarInt(), buf.readList(MapMarker::read), buf.readVarInt(), buf.readVarInt(), buf.readVarIntArray(8),
                    buf.readVarInt(), buf.readVarInt(), buf.readUtf(256));
        }

        private void write(FriendlyByteBuf buf) {
            buf.writeVarInt(kingId);
            buf.writeVarInt(page);
            buf.writeBoolean(open);
            buf.writeCollection(members, (b, m) -> m.write(b));
            buf.writeByteArray(map);
            buf.writeVarInt(mapScale);
            buf.writeCollection(markers, (b, m) -> m.write(b));
            buf.writeVarInt(cityState);
            buf.writeVarInt(cityProgress);
            buf.writeVarIntArray(upgrades);
            buf.writeVarInt(best);
            buf.writeVarInt(peaceDays);
            buf.writeUtf(note, 256);
        }

        @Override
        public Type<KingPage> type() {
            return TYPE;
        }
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(KingAction.TYPE, KingAction.CODEC);
        PayloadTypeRegistry.playS2C().register(KingPage.TYPE, KingPage.CODEC);
        PayloadTypeRegistry.playS2C().register(BaseStatus.TYPE, BaseStatus.CODEC);
        PayloadTypeRegistry.playC2S().register(BaseCommand.TYPE, BaseCommand.CODEC);
        PayloadTypeRegistry.playS2C().register(ArmyStatus.TYPE, ArmyStatus.CODEC);
        PayloadTypeRegistry.playC2S().register(ArmyCommand.TYPE, ArmyCommand.CODEC);
        PayloadTypeRegistry.playS2C().register(RealmTime.TYPE, RealmTime.CODEC);
        PayloadTypeRegistry.playS2C().register(Shake.TYPE, Shake.CODEC);
        PayloadTypeRegistry.playS2C().register(ExtremeTitle.TYPE, ExtremeTitle.CODEC);
        PayloadTypeRegistry.playS2C().register(ChessOpen.TYPE, ChessOpen.CODEC);
        PayloadTypeRegistry.playS2C().register(ChessUpdate.TYPE, ChessUpdate.CODEC);
        PayloadTypeRegistry.playS2C().register(ChessClose.TYPE, ChessClose.CODEC);
        PayloadTypeRegistry.playS2C().register(HorrorState.TYPE, HorrorState.CODEC);
        PayloadTypeRegistry.playS2C().register(Music.TYPE, Music.CODEC);
        PayloadTypeRegistry.playS2C().register(ChessGrade.TYPE, ChessGrade.CODEC);
        PayloadTypeRegistry.playS2C().register(GradeMusic.TYPE, GradeMusic.CODEC);
        PayloadTypeRegistry.playS2C().register(KeypadOpen.TYPE, KeypadOpen.CODEC);
        PayloadTypeRegistry.playS2C().register(KeypadResult.TYPE, KeypadResult.CODEC);
        PayloadTypeRegistry.playC2S().register(KeypadCode.TYPE, KeypadCode.CODEC);
        PayloadTypeRegistry.playC2S().register(ChessMove.TYPE, ChessMove.CODEC);
        PayloadTypeRegistry.playC2S().register(ChessResign.TYPE, ChessResign.CODEC);
    }
}
