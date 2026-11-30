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

    public static void sayRaw(ServerPlayer player, Component message) {
        player.sendSystemMessage(message);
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
