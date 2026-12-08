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

    // v2
    public static final SoundEvent KNIGHT_WHIMPER = register("knight.whimper");
    public static final SoundEvent KNIGHT_HAPPY = register("knight.happy");
    public static final SoundEvent KNIGHT_EAT = register("knight.eat");
    public static final SoundEvent KNIGHT_BUMP = register("knight.bump");
    public static final SoundEvent KNIGHT_STARTLE = register("knight.startle");
    public static final SoundEvent GENERATOR_HUM = register("generator.hum");
    public static final SoundEvent GENERATOR_SHUTDOWN = register("generator.shutdown");
    public static final SoundEvent KEYPAD_BEEP = register("keypad.beep");
    public static final SoundEvent KEYPAD_ERROR = register("keypad.error");
    public static final SoundEvent KEYPAD_SUCCESS = register("keypad.success");
    public static final SoundEvent LAB_ALARM = register("lab.alarm");
    public static final SoundEvent MONSTER_PETRIFY = register("monster.petrify");
    public static final SoundEvent MONSTER_CLIMB = register("monster.climb");
    public static final SoundEvent MONSTER_GRAB = register("monster.grab");
    public static final SoundEvent MONSTER_FALL = register("monster.fall");
    public static final SoundEvent MONSTER_TRAITOR = register("monster.traitor");
    public static final SoundEvent QUEEN_SHADOW_SUMMON = register("queen.shadow_summon");
    public static final SoundEvent CHESS_GRADE_GOOD = register("chess.grade_good");
    public static final SoundEvent CHESS_GRADE_BAD = register("chess.grade_bad");
    public static final SoundEvent CHESS_GRADE_SECRET = register("chess.grade_secret");

    // v3
    public static final SoundEvent GRADE_ROOK_SACRIFICE = register("grade.rook_sacrifice");   // sacraficestherook
    public static final SoundEvent MUSIC_EXTREME_BRILLIANT = register("music.extreme_brilliant"); // Musicforbril (loops)
    public static final SoundEvent GRADE_CHECKWAVE = register("grade.checkwave");
    public static final SoundEvent GRADE_POP = register("grade.pop");
    public static final SoundEvent INFECTION_AMBIENT = register("infection.ambient");
    public static final SoundEvent INFECTION_SPREAD = register("infection.spread");
    public static final SoundEvent INFECTION_HURT = register("infection.hurt");
    public static final SoundEvent CRYSTAL_HUM = register("crystal.hum");
    public static final SoundEvent CANNON_FIRE = register("cannon.fire");
    public static final SoundEvent CANNON_IMPACT = register("cannon.impact");
    public static final SoundEvent GLUE_PLACE = register("glue.place");
    public static final SoundEvent MINER_DIG = register("miner.dig");
    public static final SoundEvent KNIGHT_MINER_BONK = register("knight_miner.bonk");
    public static final SoundEvent BISHOP_MINER_ALERT = register("bishop_miner.alert");
    public static final SoundEvent BISHOP_MINER_CRASH = register("bishop_miner.crash");
    public static final SoundEvent ROOK_MINER_AMBIENT = register("rook_miner.ambient");
    public static final SoundEvent BIRD_SCREECH = register("bird.screech");
    public static final SoundEvent BIRD_FLAP = register("bird.flap");
    public static final SoundEvent SPIDER_SKITTER = register("spider.skitter");
    public static final SoundEvent SPIDER_DROP = register("spider.drop");
    public static final SoundEvent SPIDER_HISS = register("spider.hiss");

    // v4
    public static final SoundEvent PAWN_MINER_DIG = register("pawn_miner.dig");
    public static final SoundEvent PAWN_MINER_AMBIENT = register("pawn_miner.ambient");
    public static final SoundEvent PORTAL_AMBIENT = register("chess_portal.ambient");
    public static final SoundEvent PORTAL_OPEN = register("chess_portal.open");
    public static final SoundEvent PORTAL_TRAVEL = register("chess_portal.travel");
    public static final SoundEvent GOLDEN_ROOK_AMBIENT = register("golden_rook.ambient");
    public static final SoundEvent GOLDEN_ROOK_ACCEPT = register("golden_rook.accept");
    public static final SoundEvent GOLDEN_ROOK_BARTER = register("golden_rook.barter");
    public static final SoundEvent GOLDEN_ROOK_REFUSE = register("golden_rook.refuse");
    public static final SoundEvent MUSIC_CHESS_REALM = register("music.chess_realm");

    // v5
    public static final SoundEvent BOSS_EMERGE = register("boss.emerge");
    public static final SoundEvent BOSS_ROAR = register("boss.roar");
    public static final SoundEvent BOSS_SLAM = register("boss.slam");
    public static final SoundEvent BOSS_SWEEP = register("boss.sweep");
    public static final SoundEvent BOSS_HURT = register("boss.hurt");
    public static final SoundEvent BOSS_DEATH = register("boss.death");
    public static final SoundEvent MUSIC_BOSS = register("music.boss");
    public static final SoundEvent EXTREME_STING = register("extreme.sting");
    public static final SoundEvent KNIFE_SCRAPE = register("knife.scrape");

    // v6
    public static final SoundEvent TRIAN_BEGIN = register("trian.begin");
    public static final SoundEvent MUSIC_TRIAN = register("music.trian");

    // v7
    public static final SoundEvent BLACK_SENTINEL_AMBIENT = register("black_sentinel.ambient");
    public static final SoundEvent BLACK_SENTINEL_BASH = register("black_sentinel.bash");
    public static final SoundEvent BLACK_SENTINEL_HURT = register("black_sentinel.hurt");
    public static final SoundEvent BLACK_SENTINEL_DEATH = register("black_sentinel.death");
    public static final SoundEvent CHECKER_WRAITH_AMBIENT = register("checker_wraith.ambient");
    public static final SoundEvent CHECKER_WRAITH_CHARGE = register("checker_wraith.charge");
    public static final SoundEvent CHECKER_WRAITH_HURT = register("checker_wraith.hurt");
    public static final SoundEvent CHECKER_WRAITH_DEATH = register("checker_wraith.death");
    public static final SoundEvent TRIAN_HUNTER_AMBIENT = register("trian_hunter.ambient");
    public static final SoundEvent TRIAN_HUNTER_POUNCE = register("trian_hunter.pounce");
    public static final SoundEvent TRIAN_HUNTER_HURT = register("trian_hunter.hurt");
    public static final SoundEvent TRIAN_HUNTER_DEATH = register("trian_hunter.death");
    public static final SoundEvent TRIGON_AMBIENT = register("trigon.ambient");
    public static final SoundEvent TRIGON_DISSOLVE = register("trigon.dissolve");
    public static final SoundEvent CHECKER_BOAR_AMBIENT = register("checker_boar.ambient");
    public static final SoundEvent CHECKER_BOAR_HURT = register("checker_boar.hurt");
    public static final SoundEvent CHECKER_BOAR_DEATH = register("checker_boar.death");
    public static final SoundEvent EBONY_HEN_AMBIENT = register("ebony_hen.ambient");
    public static final SoundEvent EBONY_HEN_HURT = register("ebony_hen.hurt");
    public static final SoundEvent EBONY_HEN_DEATH = register("ebony_hen.death");
    public static final SoundEvent EBONY_HEN_LAY = register("ebony_hen.lay");
    public static final SoundEvent CHESS_CITIZEN_AMBIENT = register("chess_citizen.ambient");
    public static final SoundEvent CHESS_CITIZEN_TRADE = register("chess_citizen.trade");
    public static final SoundEvent CHESS_CITIZEN_NO = register("chess_citizen.no");
    public static final SoundEvent CHESS_CITIZEN_HURT = register("chess_citizen.hurt");
    public static final SoundEvent ROOK_GUARD_AMBIENT = register("rook_guard.ambient");
    public static final SoundEvent ROOK_GUARD_SWING = register("rook_guard.swing");
    public static final SoundEvent CITY_BELL = register("city.bell");
    public static final SoundEvent WHITE_PIECE_TAME = register("white_piece.tame");
    public static final SoundEvent WHITE_PIECE_TAME_FAIL = register("white_piece.tame_fail");
    public static final SoundEvent WHITE_PIECE_AMBIENT = register("white_piece.ambient");
    public static final SoundEvent ARMY_COMMAND = register("army.command");
    public static final SoundEvent ARMY_HORN = register("army.horn");
    public static final SoundEvent CHEST_CASTLE_OPEN = register("chest.castle_open");

    // v8
    public static final SoundEvent PIECE_EAT = register("piece.eat");
    public static final SoundEvent ARMY_DELIVER = register("army.deliver");
    public static final SoundEvent ARMY_CRAFT = register("army.craft");
    public static final SoundEvent ARMY_BUILD = register("army.build");
    public static final SoundEvent TERRITORY_CAPTURE = register("territory.capture");
    public static final SoundEvent MINE_FLAG_PLACE = register("mine_flag.place");
    public static final SoundEvent BASE_CLAIM = register("base.claim");

    private ModSounds() {}

    private static SoundEvent register(String path) {
        Identifier id = TheChessPeaDoor.id(path);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static void init() {}
}
