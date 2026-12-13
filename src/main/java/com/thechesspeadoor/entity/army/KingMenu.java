package com.thechesspeadoor.entity.army;

import com.thechesspeadoor.network.ModPayloads;
import com.thechesspeadoor.network.ModPayloads.KingAction;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * v9 White King menu pages «Армия / Комнаты / Интеллект / Карта / Город» (ARCHITECTURE.md §59–§62): the server side of
 * {@code king_action} and the {@code king_page} reply.
 */
public final class KingMenu {
    private KingMenu() {}

    public static void init() {
        ServerPlayNetworking.registerGlobalReceiver(KingAction.TYPE, (payload, ctx) -> onAction(ctx.player(), payload));
    }

    private static void onAction(ServerPlayer player, KingAction msg) {
        if (!(player.level().getEntity(msg.kingId()) instanceof WhiteKingEntity king) || !king.isOwnedBy(player)
                || king.distanceToSqr(player) > 128 * 128) return;
        ServerLevel level = player.level();
        int page = msg.arg();
        String result = null;
        boolean open = false;
        switch (msg.action()) {
            case KingAction.OPEN_ARMY -> {
                ArmyManager.sendStatus(player, king, true);
                return;
            }
            case KingAction.PAGE -> open = true;
            case KingAction.UPGRADE -> {
                page = KingAction.PAGE_INTELLECT;
                result = upgrade(player, king, member(level, king, msg.entity()));
            }
            case KingAction.ROOM_SELECT -> {
                page = KingAction.PAGE_ROOMS;
                result = RoomDivider.select(player, member(level, king, msg.entity()));
            }
            case KingAction.ROOM_CLEAR -> {
                page = KingAction.PAGE_ROOMS;
                WhitePieceEntity m = member(level, king, msg.entity());
                if (m != null) {
                    ArmyData.get(level.getServer()).setRoom(m.getUUID(), null);
                    result = "gui.thechesspeadoor.rooms.msg.cleared";
                }
            }
            case KingAction.CITY_BUILD -> {
                page = KingAction.PAGE_CITY;
                result = CityBuilder.order(player, king);
            }
            case KingAction.CITY_UPGRADE -> {
                result = CityBuilder.upgrade(player, king, msg.arg());
                page = KingAction.PAGE_CITY;
            }
            case KingAction.NEGOTIATE -> {
                page = KingAction.PAGE_CITY;
                result = Negotiation.start(player, king);
            }
            default -> {}
        }
        if (result != null) player.displayClientMessage(Component.translatable(result).withStyle(ChatFormatting.GOLD), true);
        send(player, king, page, open);
    }

    @org.jetbrains.annotations.Nullable
    private static WhitePieceEntity member(ServerLevel level, WhiteKingEntity king, int id) {
        if (level.getEntity(id) instanceof WhitePieceEntity p && p.isAlive() && p.isTame() && p.ownerUUID() != null
                && p.ownerUUID().equals(king.ownerUUID()) && p.distanceToSqr(king) < WhiteKingEntity.ARMY_RANGE * WhiteKingEntity.ARMY_RANGE) {
            return p;
        }
        return null;
    }

    /** «Прокачать»: pays the next level's cost from the player's inventory. */
    public static String upgrade(ServerPlayer player, WhiteKingEntity king, @org.jetbrains.annotations.Nullable WhitePieceEntity p) {
        if (p == null) return "gui.thechesspeadoor.intellect.msg.no_member";
        int next = p.getIntellect() + 1;
        if (next > Intellect.MAX) return "gui.thechesspeadoor.intellect.msg.max";
        if (!Intellect.pay(player, next)) return "gui.thechesspeadoor.intellect.msg.cost";
        p.setIntellect(next);
        p.setHealth(p.getMaxHealth());
        ServerLevel level = player.level();
        level.sendParticles(ParticleTypes.ENCHANT, p.getX(), p.getY() + p.getBbHeight(), p.getZ(), 40, 0.4, 0.6, 0.4, 0.6);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, p.getX(), p.getY() + p.getBbHeight() * 0.5, p.getZ(), 20, 0.3, 0.5, 0.3, 0.2);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 1.0F, 1.2F);
        return "gui.thechesspeadoor.intellect.msg.up" + next;
    }

    /** Sends the page data (with {@code open} the client opens / switches to that page). */
    public static void send(ServerPlayer player, WhiteKingEntity king, int page, boolean open) {
        ServerLevel level = player.level();
        List<WhitePieceEntity> army = new ArrayList<>(ArmyManager.members(level, king));
        army.sort(Comparator.comparingInt((WhitePieceEntity p) -> -p.getKind().ordinal()).thenComparing(WhitePieceEntity::shortId));
        ArmyData data = ArmyData.get(level.getServer());
        List<ModPayloads.MemberEntry> members = new ArrayList<>();
        int best = Intellect.MIN;
        for (WhitePieceEntity p : army) {
            best = Math.max(best, p.getIntellect());
            if (members.size() >= 40) continue;
            members.add(new ModPayloads.MemberEntry(p.getId(), p.getKind().ordinal(), p.shortId(), p.getIntellect(),
                    data.room(p.getUUID()) != null, Intellect.canPay(player, p.getIntellect() + 1), p.isSleeping()));
        }
        byte[] map = new byte[0];
        List<ModPayloads.MapMarker> markers = List.of();
        int scale = CountryMap.SCALE;
        if (page == KingAction.PAGE_MAP) {
            map = CountryMap.sample(level, king.blockPosition(), king.getUUID());
            markers = CountryMap.markers(level, king);
        }
        CityBuilder.Info city = CityBuilder.info(level, king);
        ServerPlayNetworking.send(player, new ModPayloads.KingPage(king.getId(), page, open, members, map, scale, markers,
                city.state(), city.progress(), city.upgrades(), best, Negotiation.peaceDays(level, king.ownerUUID()), city.note()));
    }
}
