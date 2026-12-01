package com.thechesspeadoor.client.screen;

import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.chess.ChessGame;
import com.thechesspeadoor.chess.GameStatus;
import com.thechesspeadoor.chess.Move;
import com.thechesspeadoor.chess.MoveGrade;
import com.thechesspeadoor.chess.Position;
import com.thechesspeadoor.network.ModPayloads;
import com.thechesspeadoor.registry.ModSounds;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The chess board GUI. The player is White (board seen from White). Server-authoritative: clicks send
 * {@code chess_move}; the shared engine is only used for legal-move highlighting.
 */
public class ChessScreen extends Screen {
    private static final Identifier BOARD = TheChessPeaDoor.id("textures/gui/chess/board.png");
    private static final Identifier PIECES = TheChessPeaDoor.id("textures/gui/chess/pieces.png");
    /** 176x16: 11 circles of 16x16 in {@link MoveGrade} order. */
    private static final Identifier GRADES = TheChessPeaDoor.id("textures/gui/chess/grades.png");
    private static final int PANEL_WIDTH = 150;
    private static final int[] PROMO_TYPES = {Position.QUEEN, Position.ROOK, Position.BISHOP, Position.KNIGHT};

    /** The game currently shown (also kept while the screen is closed). */
    @Nullable
    private static ChessScreen.State state;

    private static final class State {
        final int gameId;
        final String startFen;
        List<String> moves;
        boolean thinking;
        ChessGame game;
        @Nullable
        Component result;
        final java.util.Map<Integer, MoveGrade> grades = new java.util.HashMap<>();

        State(int gameId, String startFen, List<String> moves, boolean thinking) {
            this.gameId = gameId;
            this.startFen = startFen;
            this.moves = moves;
            this.thinking = thinking;
            this.game = ChessGame.replay(startFen, moves);
        }
    }

    private int square = 24;
    private int frame = 8;
    private int boardX;
    private int boardY;
    private int selected = -1;
    private int[] targets = new int[0];
    private int promoFrom = -1;
    private int promoTo = -1;
    @Nullable
    private Button resignButton;

    public ChessScreen() {
        super(Component.translatable("gui.thechesspeadoor.chess.title"));
    }

    // ------------------------------------------------------------------ packet entry points

    public static void onOpen(ModPayloads.ChessOpen msg) {
        state = new State(msg.gameId(), msg.startFen(), new ArrayList<>(msg.moves()), msg.thinking());
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof ChessScreen cs) {
            cs.resetSelection();
        } else {
            mc.setScreen(new ChessScreen());
        }
    }

    public static void onUpdate(ModPayloads.ChessUpdate msg) {
        State s = state;
        if (s == null || s.gameId != msg.gameId()) return;
        int before = s.moves.size();
        s.moves = new ArrayList<>(msg.moves());
        s.thinking = msg.thinking();
        s.game = ChessGame.replay(s.startFen, s.moves);
        if (s.moves.size() > before) playMoveSound(s.game);
        if (Minecraft.getInstance().screen instanceof ChessScreen cs) cs.resetSelection();
    }

    public static void onClose(ModPayloads.ChessClose msg) {
        State s = state;
        if (s == null || s.gameId != msg.gameId()) return;
        String key = switch (msg.outcome()) {
            case ModPayloads.ChessClose.WIN -> "chess.thechesspeadoor.result.win";
            case ModPayloads.ChessClose.LOSS -> "chess.thechesspeadoor.result.loss";
            case ModPayloads.ChessClose.DRAW -> "chess.thechesspeadoor.result.draw";
            default -> "chess.thechesspeadoor.result.aborted";
        };
        s.result = Component.translatable(key, Component.translatable(msg.reasonKey()));
        s.thinking = false;
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.screen instanceof ChessScreen)) state = null;
    }

    public static void onGrade(ModPayloads.ChessGrade msg) {
        State s = state;
        if (s == null || s.gameId != msg.gameId()) return;
        MoveGrade grade = MoveGrade.byId(msg.grade());
        boolean isNew = s.grades.put(msg.ply(), grade) == null;
        if (!isNew) return;
        var sound = grade.isSecret() ? ModSounds.CHESS_GRADE_SECRET
                : grade == MoveGrade.GREAT ? ModSounds.CHESS_GRADE_GOOD
                : grade == MoveGrade.BLUNDER || grade == MoveGrade.WORST || grade == MoveGrade.MISSED_WIN ? ModSounds.CHESS_GRADE_BAD
                : null;
        if (sound != null) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, 1.0F));
    }

    public static boolean hasActiveGame() {
        return state != null && state.result == null;
    }

    public static void clear() {
        state = null;
    }

    private static void playMoveSound(ChessGame game) {
        int last = game.lastMove();
        Position p = game.position();
        var sound = p.inCheck() ? ModSounds.CHESS_CHECK : Move.isCapture(last) ? ModSounds.CHESS_CAPTURE : ModSounds.CHESS_MOVE;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, 1.0F));
    }

    // ------------------------------------------------------------------ layout

    @Override
    protected void init() {
        int avail = Math.min(this.height - 16, this.width - PANEL_WIDTH - 24);
        // board texture: 8 px frame + 8 x 24 px squares = 208 px; keep the 1:3 frame/square ratio
        square = Math.max(12, (int) Math.floor(avail / (8.0 + 2.0 / 3.0)));
        frame = Math.max(4, square / 3);
        int total = boardSize();
        int contentWidth = total + 12 + PANEL_WIDTH;
        boardX = Math.max(4, (this.width - contentWidth) / 2);
        boardY = Math.max(4, (this.height - total) / 2);
        int px = boardX + total + 12;
        resignButton = addRenderableWidget(Button.builder(Component.translatable("gui.thechesspeadoor.chess.resign"), b -> resign())
                .bounds(px, boardY + total - 44, PANEL_WIDTH, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.thechesspeadoor.chess.close"), b -> onClose())
                .bounds(px, boardY + total - 20, PANEL_WIDTH, 20).build());
    }

    private int boardSize() {
        return square * 8 + frame * 2;
    }

    private void resetSelection() {
        selected = -1;
        targets = new int[0];
        promoFrom = promoTo = -1;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        super.removed();
        if (state != null && state.result != null) state = null;
    }

    private void resign() {
        State s = state;
        if (s == null || s.result != null) {
            onClose();
            return;
        }
        ClientPlayNetworking.send(new ModPayloads.ChessResign(s.gameId));
    }

    // ------------------------------------------------------------------ coordinates

    private int squareX(int sq) {
        return boardX + frame + (sq & 7) * square;
    }

    private int squareY(int sq) {
        return boardY + frame + (7 - (sq >>> 3)) * square;
    }

    private int squareAt(double mx, double my) {
        int c = (int) Math.floor((mx - boardX - frame) / square);
        int r = (int) Math.floor((my - boardY - frame) / square);
        if (c < 0 || c > 7 || r < 0 || r > 7) return -1;
        return (7 - r) * 8 + c;
    }

    // ------------------------------------------------------------------ rendering

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        State s = state;
        if (s == null) {
            onClose();
            return;
        }
        if (resignButton != null) resignButton.active = s.result == null;
        int total = boardSize();
        g.blit(RenderPipelines.GUI_TEXTURED, BOARD, boardX, boardY, 0.0F, 0.0F, total, total, 208, 208, 256, 256);
        Position pos = s.game.position();
        int last = s.game.lastMove();
        if (last != Move.NONE) {
            highlight(g, Move.from(last), 0x6688AA22);
            highlight(g, Move.to(last), 0x88AACC33);
        }
        if (pos.inCheck()) highlight(g, pos.kingSquare(pos.side), 0xAAE02020);
        if (selected >= 0) highlight(g, selected, 0x8855AAFF);
        int hover = squareAt(mouseX, mouseY);
        if (hover >= 0 && s.result == null) g.renderOutline(squareX(hover), squareY(hover), square, square, 0x80FFFFFF);
        for (int sq = 0; sq < 64; sq++) {
            int piece = pos.board[sq];
            if (piece != Position.NO_PIECE) drawPiece(g, piece, squareX(sq), squareY(sq), square);
        }
        for (int t : targets) {
            int to = Move.to(t);
            int d = Math.max(4, square / 4);
            int cx = squareX(to) + square / 2, cy = squareY(to) + square / 2;
            int color = Move.isCapture(t) ? 0xC0D04040 : 0xA0202020;
            g.fill(cx - d / 2, cy - d / 2, cx + d / 2 + 1, cy + d / 2 + 1, color);
        }
        if (last != Move.NONE) {
            MoveGrade lastGrade = s.grades.get(s.game.uciMoves().size() - 1);
            if (lastGrade != null) drawBadge(g, lastGrade, squareX(Move.to(last)) + square, squareY(Move.to(last)));
        }
        if (promoTo >= 0) renderPromotionPicker(g, mouseX, mouseY);
        renderPanel(g, s, mouseX, mouseY);
        super.render(g, mouseX, mouseY, partial);
    }

    /** Grade badge whose top-right corner is at (right, top): coloured circle + symbol. */
    private void drawBadge(GuiGraphics g, MoveGrade grade, int right, int top) {
        int size = Math.max(10, Math.min(16, square * 2 / 3));
        int x = right - size + size / 4, y = top - size / 4;
        g.blit(RenderPipelines.GUI_TEXTURED, GRADES, x, y, grade.ordinal() * 16.0F, 0.0F, size, size, 16, 16, 176, 16);
        String sym = grade.symbol();
        float scale = Math.min(1.0F, (size - 2) / (float) Math.max(1, this.font.width(sym)));
        scale = Math.max(0.45F, scale);
        g.pose().pushMatrix();
        g.pose().translate(x + size / 2.0F, y + size / 2.0F - 4.0F * scale);
        g.pose().scale(scale, scale);
        g.drawString(this.font, sym, -this.font.width(sym) / 2, 0, 0xFFFFFFFF, true);
        g.pose().popMatrix();
    }

    private void highlight(GuiGraphics g, int sq, int color) {
        g.fill(squareX(sq), squareY(sq), squareX(sq) + square, squareY(sq) + square, color);
    }

    private void drawPiece(GuiGraphics g, int piece, int x, int y, int size) {
        int color = Position.colorOf(piece);
        int type = Position.typeOf(piece);
        // sprite columns: 0 King, 1 Queen, 2 Rook, 3 Bishop, 4 Knight, 5 Pawn
        int col = switch (type) {
            case Position.KING -> 0;
            case Position.QUEEN -> 1;
            case Position.ROOK -> 2;
            case Position.BISHOP -> 3;
            case Position.KNIGHT -> 4;
            default -> 5;
        };
        g.blit(RenderPipelines.GUI_TEXTURED, PIECES, x, y, col * 32.0F, color * 32.0F, size, size, 32, 32, 192, 64);
    }

    private void renderPromotionPicker(GuiGraphics g, int mouseX, int mouseY) {
        int x = squareX(promoTo);
        int y = squareY(promoTo);
        g.fill(x - 2, y - 2, x + square + 2, y + square * 4 + 2, 0xF0101010);
        for (int i = 0; i < 4; i++) {
            int py = y + i * square;
            if (mouseX >= x && mouseX < x + square && mouseY >= py && mouseY < py + square) {
                g.fill(x, py, x + square, py + square, 0x6055AAFF);
            }
            drawPiece(g, Position.pieceCode(Position.WHITE, PROMO_TYPES[i]), x, py, square);
        }
    }

    private void renderPanel(GuiGraphics g, State s, int mouseX, int mouseY) {
        int total = boardSize();
        int px = boardX + total + 12;
        int py = boardY;
        g.fill(px - 4, py, px + PANEL_WIDTH + 4, py + total, 0xC0080808);
        g.drawString(this.font, this.title.copy().withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), px, py + 4, 0xFFFFFFFF);
        Component status;
        if (s.result != null) {
            status = s.result.copy().withStyle(ChatFormatting.GOLD);
        } else if (s.thinking || s.game.sideToMove() == Position.BLACK) {
            int dots = (int) ((System.currentTimeMillis() / 400L) % 4);
            status = Component.translatable("gui.thechesspeadoor.chess.thinking").append(".".repeat(dots))
                    .withStyle(ChatFormatting.RED, ChatFormatting.ITALIC);
        } else {
            GameStatus st = s.game.status();
            status = Component.translatable(s.game.position().inCheck() && st == GameStatus.ONGOING
                    ? "gui.thechesspeadoor.chess.your_move_check" : "gui.thechesspeadoor.chess.your_move")
                    .withStyle(ChatFormatting.GRAY);
        }
        g.drawWordWrap(this.font, status, px, py + 18, PANEL_WIDTH, 0xFFFFFFFF);
        int lastPly = s.game.uciMoves().size() - 1;
        MoveGrade lastGrade = s.grades.get(lastPly);
        if (lastGrade != null) {
            Component gradeLine = Component.literal(lastGrade.symbol() + " ").append(Component.translatable(lastGrade.translationKey()));
            g.drawString(this.font, gradeLine, px, py + 38, 0xFF000000 | gradeTextColor(lastGrade), true);
        }
        g.drawString(this.font, Component.translatable("gui.thechesspeadoor.chess.moves").withStyle(ChatFormatting.DARK_GRAY),
                px, py + 50, 0xFFFFFFFF);
        List<String> san = s.game.sanMoves();
        int lineTop = py + 62;
        int maxLines = Math.max(1, (total - 62 - 52) / 10);
        int pairs = (san.size() + 1) / 2;
        int first = Math.max(0, pairs - maxLines);
        for (int i = first; i < pairs; i++) {
            String w = san.get(i * 2);
            String b = i * 2 + 1 < san.size() ? san.get(i * 2 + 1) : "";
            int y = lineTop + (i - first) * 10;
            g.drawString(this.font, (i + 1) + ".", px, y, 0xFF808080);
            g.drawString(this.font, w, px + 24, y, 0xFFE8E0D0);
            drawGradeSuffix(g, s.grades.get(i * 2), px + 24 + this.font.width(w) + 1, y);
            g.drawString(this.font, b, px + 86, y, 0xFFC04040);
            if (!b.isEmpty()) drawGradeSuffix(g, s.grades.get(i * 2 + 1), px + 86 + this.font.width(b) + 1, y);
        }
    }

    private void drawGradeSuffix(GuiGraphics g, @Nullable MoveGrade grade, int x, int y) {
        if (grade == null || grade == MoveGrade.INTERESTING) return;
        g.drawString(this.font, grade.symbol(), x, y, 0xFF000000 | gradeTextColor(grade), false);
    }

    /** Badge colours are dark for some grades: lighten them for text on the dark panel. */
    private static int gradeTextColor(MoveGrade grade) {
        return switch (grade) {
            case ALIEN -> 0x2EDB6A;
            case NETHERITE -> 0xB07CD8;
            case GREAT -> 0x6E9BFF;
            case UNCERTAIN -> 0xFF8FA0;
            case WEAK -> 0xC8955A;
            default -> grade.color();
        };
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        State s = state;
        if (s == null || s.result != null || event.button() != 0) return false;
        double mx = event.x(), my = event.y();
        if (promoTo >= 0) {
            int x = squareX(promoTo), y = squareY(promoTo);
            if (mx >= x && mx < x + square && my >= y && my < y + square * 4) {
                int idx = (int) ((my - y) / square);
                int type = PROMO_TYPES[Math.max(0, Math.min(3, idx))];
                for (int t : targets) {
                    if (Move.from(t) == promoFrom && Move.to(t) == promoTo && Move.isPromotion(t) && Move.promotionType(t) == type) {
                        sendMove(s, t);
                        break;
                    }
                }
            }
            promoFrom = promoTo = -1;
            resetSelection();
            return true;
        }
        int sq = squareAt(mx, my);
        if (sq < 0) return false;
        if (s.thinking || s.game.sideToMove() != Position.WHITE) return true;
        Position pos = s.game.position();
        if (selected >= 0) {
            int chosen = Move.NONE;
            boolean promo = false;
            for (int t : targets) {
                if (Move.to(t) == sq) {
                    chosen = t;
                    promo = Move.isPromotion(t);
                    break;
                }
            }
            if (chosen != Move.NONE) {
                if (promo) {
                    promoFrom = selected;
                    promoTo = sq;
                } else {
                    sendMove(s, chosen);
                    resetSelection();
                }
                return true;
            }
        }
        int piece = pos.board[sq];
        if (piece != Position.NO_PIECE && Position.colorOf(piece) == Position.WHITE && sq != selected) {
            selected = sq;
            List<Integer> list = new ArrayList<>();
            for (int m : pos.legalMoves()) {
                if (Move.from(m) == sq) list.add(m);
            }
            targets = list.stream().mapToInt(Integer::intValue).toArray();
        } else {
            resetSelection();
        }
        return true;
    }

    private void sendMove(State s, int move) {
        ClientPlayNetworking.send(new ModPayloads.ChessMove(s.gameId, Move.toUci(move)));
        // optimistic local update; the server's chess_update is authoritative
        if (s.game.play(move)) {
            s.moves = new ArrayList<>(s.game.uciMoves());
            s.thinking = true;
            playMoveSound(s.game);
        }
    }
}
