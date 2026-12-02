package com.thechesspeadoor.story;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.thechesspeadoor.TheChessPeaDoor;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.entity.player.Player;

/**
 * Persistent per-player story progression (Fabric data attachment, copied on death).
 *
 * @param stage          1..8 = next night to play, {@link #COMPLETED} = story finished
 *                       (v2: 6 = rematch, 7 = ending night, 8 = base siege; v1 saves with stage 6 continue at the rematch)
 * @param lastEventNight overworld day index of the last night whose event was started (-1 = none)
 * @param pendingNight   day index of the night awaiting its dawn resolution (-1 = none)
 * @param failed         the player was caught / fled during {@code pendingNight}: the night repeats
 */
public record NightProgress(int stage, long lastEventNight, long pendingNight, boolean failed) {
    public static final int FIRST_STAGE = 1;
    /** The last v1 night (the King's night). Killing the King advances to {@link #REMATCH}. */
    public static final int LAST_STAGE = 5;
    public static final int REMATCH = 6;
    public static final int ENDING = 7;
    public static final int SIEGE = 8;
    /** The last playable night. */
    public static final int FINAL_STAGE = 8;
    public static final int COMPLETED = 9;
    public static final NightProgress DEFAULT = new NightProgress(FIRST_STAGE, -1L, -1L, false);

    public static final Codec<NightProgress> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("stage", FIRST_STAGE).forGetter(NightProgress::stage),
            Codec.LONG.optionalFieldOf("last_event_night", -1L).forGetter(NightProgress::lastEventNight),
            Codec.LONG.optionalFieldOf("pending_night", -1L).forGetter(NightProgress::pendingNight),
            Codec.BOOL.optionalFieldOf("failed", false).forGetter(NightProgress::failed)
    ).apply(i, NightProgress::new));

    public static final AttachmentType<NightProgress> ATTACHMENT = AttachmentRegistry.create(
            TheChessPeaDoor.id("night_progress"),
            b -> b.persistent(CODEC).copyOnDeath().initializer(() -> DEFAULT));

    public NightProgress {
        stage = Math.max(FIRST_STAGE, Math.min(COMPLETED, stage));
    }

    public static void init() {
        // class loading registers the attachment type
    }

    public static NightProgress get(Player player) {
        NightProgress p = player.getAttached(ATTACHMENT);
        return p == null ? DEFAULT : p;
    }

    public static void set(Player player, NightProgress progress) {
        player.setAttached(ATTACHMENT, progress);
    }

    public boolean isCompleted() {
        return stage >= COMPLETED;
    }

    public NightProgress withStage(int newStage) {
        return new NightProgress(newStage, lastEventNight, pendingNight, failed);
    }

    public NightProgress eventStarted(long night) {
        return new NightProgress(stage, night, night, false);
    }

    public NightProgress markFailed() {
        return pendingNight < 0 ? this : new NightProgress(stage, lastEventNight, pendingNight, true);
    }

    /** Dawn: advance unless the player failed the night. */
    public NightProgress resolveDawn() {
        int next = failed ? stage : Math.min(COMPLETED, stage + 1);
        return new NightProgress(next, lastEventNight, -1L, false);
    }

    public NightProgress completed() {
        return new NightProgress(COMPLETED, lastEventNight, -1L, false);
    }

    /** The night was won early (King killed, statue): jump to {@code newStage}, nothing pending at dawn. */
    public NightProgress advancedTo(int newStage) {
        return new NightProgress(newStage, lastEventNight, -1L, false);
    }

    public NightProgress reset() {
        return DEFAULT;
    }
}
