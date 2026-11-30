package com.thechesspeadoor.util;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/** Sounds heard by a single player only (jump-scare stings etc). */
public final class SoundHelper {
    private SoundHelper() {}

    public static void playTo(ServerPlayer player, SoundEvent sound, SoundSource source, double x, double y, double z,
                              float volume, float pitch) {
        player.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), source,
                x, y, z, volume, pitch, player.getRandom().nextLong()));
    }
}
