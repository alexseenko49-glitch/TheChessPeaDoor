package com.thechesspeadoor.network;

import com.thechesspeadoor.TheChessPeaDoor;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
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

    // ------------------------------------------------------------------ C2S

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

    public static void register() {
        PayloadTypeRegistry.playS2C().register(ChessOpen.TYPE, ChessOpen.CODEC);
        PayloadTypeRegistry.playS2C().register(ChessUpdate.TYPE, ChessUpdate.CODEC);
        PayloadTypeRegistry.playS2C().register(ChessClose.TYPE, ChessClose.CODEC);
        PayloadTypeRegistry.playS2C().register(HorrorState.TYPE, HorrorState.CODEC);
        PayloadTypeRegistry.playS2C().register(Music.TYPE, Music.CODEC);
        PayloadTypeRegistry.playC2S().register(ChessMove.TYPE, ChessMove.CODEC);
        PayloadTypeRegistry.playC2S().register(ChessResign.TYPE, ChessResign.CODEC);
    }
}
