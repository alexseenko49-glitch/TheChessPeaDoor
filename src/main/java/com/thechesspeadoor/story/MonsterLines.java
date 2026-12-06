package com.thechesspeadoor.story;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;

/**
 * The Chess Monster's chat lines. The signature lines are literal and identical in every language;
 * only the speaker name is translated.
 */
public final class MonsterLines {
    public static final String OFFER = "Сыграем?";
    public static final String COUNT_1 = "1...";
    public static final String COUNT_2 = "2...";
    public static final String COUNT_3 = "3...";
    public static final String WIN = "Не может быть...";
    public static final String DRAW = "Ничья... В следующий раз.";
    public static final String BRILLIANT = "BRILIAAAAAAAAAAAAAAAANT";
    public static final String CHECK = "CHECK";
    public static final String MATE = "Мат.";
    // v2
    public static final String GRADE_ALIEN = "ч...что?! ЭТО НЕВОЗМОЖНЫЙ ХОД, ТЫ... НЕТ! ТЫ МАГНУС?!";
    public static final String GRADE_TOTAL = "ЧТО?! ТЫ ПОНИМАЕШЬ, ЧТО ТОЛЬКО ЧТО СДЕЛАЛ ЛУЧШИЙ ХОД ВО ВСЕЙ ВСЕЛЕННОЙ!?";
    public static final String GRADE_NETHERITE = "Что?!";
    public static final String GRADE_BRILLIANT = "BRILIAAAAAAAAAAAANT!";
    public static final String GRADE_WORST = "Ты сделал самый худший ход... В ИСТОРИИ ЧЕЛОВЕЧЕСТВА И ШАХМАТ!";
    public static final String GRADE_UNCERTAIN = "Так постой Ка... это BRILIAAAAAANT или очередной зевок? Эм? Как мне решить?!";
    /** "I can take your ..." + accusative piece name. */
    public static final String GRADE_BLUNDER_PREFIX = "Я могу забрать ";
    /** v3: the commentator shout for {@code MoveGrade.ROOK_SACRIFICE}. */
    public static final String ROOK_SACRIFICE_SHOUT = "HE SACRIFICES THE ROOOOOOK!";
    public static final String PETRIFY = "Нет нет... только не это... я превращаюсь в статую, НЕЕЕЕЕЕЕЕТ!";
    public static final String TRAITOR = "Ты?! Предатель... Ты помогаешь учёному!";
    public static final String ACCEPT_BUTTON = "[Принять]";
    public static final String DECLINE_BUTTON = "[Отказаться]";

    private MonsterLines() {}

    public static MutableComponent speaker() {
        return Component.literal("<")
                .append(Component.translatable("entity.thechesspeadoor.chess_monster"))
                .append(">")
                .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
    }

    public static Component line(String text) {
        return Component.empty().append(speaker()).append(Component.literal(" " + text).withStyle(ChatFormatting.RED));
    }

    public static void say(ServerPlayer player, String text) {
        player.sendSystemMessage(line(text));
    }

    /** A loud line: bold gold, also shown above the hotbar. */
    public static void shout(ServerPlayer player, String text) {
        Component msg = Component.empty().append(speaker())
                .append(Component.literal(" " + text).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        player.sendSystemMessage(msg);
        player.displayClientMessage(Component.literal(text).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
    }

    public static void sayRaw(ServerPlayer player, Component message) {
        player.sendSystemMessage(message);
    }

    /** Russian accusative with the possessive: твоего ферзя, твою ладью, ... ({@code type} = Position piece type). */
    public static String yourPieceAccusative(int type) {
        return switch (type) {
            case 0 -> "твою пешку";
            case 1 -> "твоего коня";
            case 2 -> "твоего слона";
            case 3 -> "твою ладью";
            case 4 -> "твоего ферзя";
            default -> "твоего короля";
        };
    }

    /** The monster's chat reaction to a move grade of the player, or null for none. */
    @org.jetbrains.annotations.Nullable
    public static String gradeReaction(com.thechesspeadoor.chess.MoveGrade grade, int threatenedPiece) {
        return switch (grade) {
            case ALIEN -> GRADE_ALIEN;
            case TOTAL_ANNIHILATION -> GRADE_TOTAL;
            case NETHERITE -> GRADE_NETHERITE;
            case BRILLIANT -> GRADE_BRILLIANT;
            case BLUNDER -> GRADE_BLUNDER_PREFIX + yourPieceAccusative(threatenedPiece < 0 ? 0 : threatenedPiece) + "!";
            case WORST -> GRADE_WORST;
            case UNCERTAIN -> GRADE_UNCERTAIN;
            default -> null;
        };
    }

    /** "Сыграем?" followed by the clickable [Принять] [Отказаться] buttons. */
    public static Component offer() {
        MutableComponent accept = Component.literal(ACCEPT_BUTTON).withStyle(Style.EMPTY
                .withColor(ChatFormatting.GREEN).withBold(true)
                .withClickEvent(new ClickEvent.RunCommand("/chesspeadoor accept"))
                .withHoverEvent(new HoverEvent.ShowText(Component.translatable("chat.thechesspeadoor.accept.hover"))));
        MutableComponent decline = Component.literal(DECLINE_BUTTON).withStyle(Style.EMPTY
                .withColor(ChatFormatting.DARK_GRAY).withBold(true)
                .withClickEvent(new ClickEvent.RunCommand("/chesspeadoor decline"))
                .withHoverEvent(new HoverEvent.ShowText(Component.translatable("chat.thechesspeadoor.decline.hover"))));
        return Component.empty().append(line(OFFER)).append(" ").append(accept).append(" ").append(decline);
    }
}
