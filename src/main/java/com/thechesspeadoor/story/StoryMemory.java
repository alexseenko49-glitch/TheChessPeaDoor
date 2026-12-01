package com.thechesspeadoor.story;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.thechesspeadoor.TheChessPeaDoor;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * v2 per-player story data (second persistent attachment next to {@link NightProgress}, copied on death).
 *
 * @param lastGameGrades   bit mask of the move grades the player earned in the latest rematch (night 6) game
 * @param bestGameGrades   bit mask of the secret grades earned in the best rematch game so far
 * @param secretEnding     all four secret grades were earned in ONE rematch game: night 7 is the statue ending
 * @param baseCenter       night 7 scout report: centre of the player's base
 * @param baseHeight       height of the base above the surrounding ground (blocks)
 * @param basePaths        frequently visited spots outside the base cell
 * @param scoutSamples     raw samples of the running scout night (persisted so a logout loses nothing)
 * @param sieges           night 8 sieges started
 * @param monsterKnockedOut the monster fell from a high base at least once
 */
public record StoryMemory(int lastGameGrades, int bestGameGrades, boolean secretEnding,
                          Optional<BlockPos> baseCenter, int baseHeight, List<BlockPos> basePaths,
                          List<ScoutSample> scoutSamples, int sieges, boolean monsterKnockedOut) {

    /** One scout observation. {@code flags}: 1 = sleeping, 2 = indoors (no sky), 4 = standing on solid ground. */
    public record ScoutSample(BlockPos pos, int flags) {
        public static final Codec<ScoutSample> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(ScoutSample::pos),
                Codec.INT.optionalFieldOf("flags", 0).forGetter(ScoutSample::flags)
        ).apply(i, ScoutSample::new));

        public boolean sleeping() {
            return (flags & 1) != 0;
        }

        public boolean indoors() {
            return (flags & 2) != 0;
        }
    }

    public static final int MAX_SAMPLES = 400;
    public static final StoryMemory DEFAULT = new StoryMemory(0, 0, false, Optional.empty(), 0, List.of(), List.of(), 0, false);

    public static final Codec<StoryMemory> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("last_game_grades", 0).forGetter(StoryMemory::lastGameGrades),
            Codec.INT.optionalFieldOf("best_game_grades", 0).forGetter(StoryMemory::bestGameGrades),
            Codec.BOOL.optionalFieldOf("secret_ending", false).forGetter(StoryMemory::secretEnding),
            BlockPos.CODEC.optionalFieldOf("base_center").forGetter(StoryMemory::baseCenter),
            Codec.INT.optionalFieldOf("base_height", 0).forGetter(StoryMemory::baseHeight),
            BlockPos.CODEC.listOf().optionalFieldOf("base_paths", List.of()).forGetter(StoryMemory::basePaths),
            ScoutSample.CODEC.listOf().optionalFieldOf("scout_samples", List.of()).forGetter(StoryMemory::scoutSamples),
            Codec.INT.optionalFieldOf("sieges", 0).forGetter(StoryMemory::sieges),
            Codec.BOOL.optionalFieldOf("monster_knocked_out", false).forGetter(StoryMemory::monsterKnockedOut)
    ).apply(i, StoryMemory::new));

    public static final AttachmentType<StoryMemory> ATTACHMENT = AttachmentRegistry.create(
            TheChessPeaDoor.id("story_memory"),
            b -> b.persistent(CODEC).copyOnDeath().initializer(() -> DEFAULT));

    public StoryMemory {
        basePaths = List.copyOf(basePaths);
        scoutSamples = List.copyOf(scoutSamples);
    }

    public static void init() {
        // class loading registers the attachment type
    }

    public static StoryMemory get(Player player) {
        StoryMemory m = player.getAttached(ATTACHMENT);
        return m == null ? DEFAULT : m;
    }

    public static void set(Player player, StoryMemory memory) {
        player.setAttached(ATTACHMENT, memory);
    }

    public static void update(Player player, java.util.function.UnaryOperator<StoryMemory> op) {
        set(player, op.apply(get(player)));
    }

    public boolean hasBase() {
        return baseCenter.isPresent();
    }

    public StoryMemory withGameGrades(int mask) {
        int secret = mask & com.thechesspeadoor.chess.MoveGrade.SECRET_MASK;
        int best = Integer.bitCount(secret) > Integer.bitCount(bestGameGrades) ? secret : bestGameGrades;
        boolean unlocked = secretEnding || secret == com.thechesspeadoor.chess.MoveGrade.SECRET_MASK;
        return new StoryMemory(mask, best, unlocked, baseCenter, baseHeight, basePaths, scoutSamples, sieges, monsterKnockedOut);
    }

    public StoryMemory withSecretEnding(boolean secret) {
        return new StoryMemory(lastGameGrades, bestGameGrades, secret, baseCenter, baseHeight, basePaths, scoutSamples, sieges, monsterKnockedOut);
    }

    public StoryMemory withSample(ScoutSample sample) {
        if (scoutSamples.size() >= MAX_SAMPLES) return this;
        List<ScoutSample> list = new ArrayList<>(scoutSamples);
        list.add(sample);
        return new StoryMemory(lastGameGrades, bestGameGrades, secretEnding, baseCenter, baseHeight, basePaths, list, sieges, monsterKnockedOut);
    }

    public StoryMemory clearSamples() {
        return new StoryMemory(lastGameGrades, bestGameGrades, secretEnding, baseCenter, baseHeight, basePaths, List.of(), sieges, monsterKnockedOut);
    }

    public StoryMemory withBase(BlockPos center, int height, List<BlockPos> paths) {
        return new StoryMemory(lastGameGrades, bestGameGrades, secretEnding, Optional.of(center), height, paths, List.of(), sieges, monsterKnockedOut);
    }

    public StoryMemory siegeStarted() {
        return new StoryMemory(lastGameGrades, bestGameGrades, secretEnding, baseCenter, baseHeight, basePaths, scoutSamples, sieges + 1, monsterKnockedOut);
    }

    public StoryMemory knockedOut() {
        return new StoryMemory(lastGameGrades, bestGameGrades, secretEnding, baseCenter, baseHeight, basePaths, scoutSamples, sieges, true);
    }
}
