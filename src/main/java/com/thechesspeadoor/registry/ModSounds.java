package com.thechesspeadoor.registry;

import com.thechesspeadoor.TheChessPeaDoor;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/**
 * All sound events of the mod. Ids must match assets/thechesspeadoor/sounds.json.
 */
public final class ModSounds {
    // The Chess Monster
    public static final SoundEvent MONSTER_AMBIENT = register("monster.ambient");
    public static final SoundEvent MONSTER_HURT = register("monster.hurt");
    public static final SoundEvent MONSTER_DEATH = register("monster.death");
    public static final SoundEvent MONSTER_SCREAM = register("monster.scream");     // night 4 "BRILIAAANT"
    public static final SoundEvent MONSTER_COUNT = register("monster.count");       // one knock per count "1..2..3"
    public static final SoundEvent MONSTER_CHECK = register("monster.check");       // night 5 "CHECK" bell toll
    public static final SoundEvent MONSTER_EMERGE = register("monster.emerge");     // night 5 rising through floor
    public static final SoundEvent MONSTER_FLEE = register("monster.flee");         // whoosh when it runs away
    public static final SoundEvent MONSTER_STING = register("monster.sting");       // jump-scare sting when it appears
    // Night 3 music. Ships with an original placeholder; users may override the ogg with a resource pack.
    public static final SoundEvent MUSIC_KOCMOC = register("music.kocmoc");
    // Chess board
    public static final SoundEvent CHESS_MOVE = register("chess.move");
    public static final SoundEvent CHESS_CAPTURE = register("chess.capture");
    public static final SoundEvent CHESS_CHECK = register("chess.check");
    // Living chess pieces
    public static final SoundEvent PIECE_STEP = register("piece.step");
    public static final SoundEvent PIECE_HIT = register("piece.hit");
    public static final SoundEvent PIECE_BREAK = register("piece.break");
    public static final SoundEvent PIECE_WINDUP = register("piece.windup");
    public static final SoundEvent PIECE_DASH = register("piece.dash");
    public static final SoundEvent PIECE_LEAP = register("piece.leap");
    public static final SoundEvent PIECE_CHARGE = register("piece.charge");
    public static final SoundEvent PIECE_PROMOTE = register("piece.promote");

    private ModSounds() {}

    private static SoundEvent register(String path) {
        Identifier id = TheChessPeaDoor.id(path);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static void init() {}
}
