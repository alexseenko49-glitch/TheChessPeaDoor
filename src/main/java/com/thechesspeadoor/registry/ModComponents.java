package com.thechesspeadoor.registry;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.entity.MonsterPhase;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Custom item data components (v2). */
public final class ModComponents {
    /**
     * The frozen pose of a {@code chess_monster_statue} (block entity &lt;-&gt; item). RENDER CONTRACT: the item
     * renderer may read it to pose the statue item.
     */
    public record StatuePose(MonsterPhase pose, float poseTime, float hunch, float yaw, float headPitch) {
        public static final StatuePose DEFAULT = new StatuePose(MonsterPhase.PETRIFYING, 60.0F, 0.0F, 0.0F, 0.0F);
        public static final Codec<StatuePose> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.xmap(MonsterPhase::byId, MonsterPhase::ordinal).optionalFieldOf("pose", MonsterPhase.PETRIFYING).forGetter(StatuePose::pose),
                Codec.FLOAT.optionalFieldOf("pose_time", 60.0F).forGetter(StatuePose::poseTime),
                Codec.FLOAT.optionalFieldOf("hunch", 0.0F).forGetter(StatuePose::hunch),
                Codec.FLOAT.optionalFieldOf("yaw", 0.0F).forGetter(StatuePose::yaw),
                Codec.FLOAT.optionalFieldOf("head_pitch", 0.0F).forGetter(StatuePose::headPitch)
        ).apply(i, StatuePose::new));
        public static final StreamCodec<ByteBuf, StatuePose> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT.map(MonsterPhase::byId, MonsterPhase::ordinal), StatuePose::pose,
                ByteBufCodecs.FLOAT, StatuePose::poseTime,
                ByteBufCodecs.FLOAT, StatuePose::hunch,
                ByteBufCodecs.FLOAT, StatuePose::yaw,
                ByteBufCodecs.FLOAT, StatuePose::headPitch,
                StatuePose::new);
    }

    public static final DataComponentType<StatuePose> STATUE_POSE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
            TheChessPeaDoor.id("statue_pose"),
            DataComponentType.<StatuePose>builder().persistent(StatuePose.CODEC).networkSynchronized(StatuePose.STREAM_CODEC).build());

    /** Which lab document a {@code lab_document} item is (see {@code item.LabDocuments}). */
    public static final DataComponentType<String> LAB_DOCUMENT = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
            TheChessPeaDoor.id("lab_document"),
            DataComponentType.<String>builder().persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8).build());

    /** v7: which structure a {@code trian_compass} tracks: 0 chess city, 1 black castle. */
    public static final DataComponentType<Integer> COMPASS_TARGET = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
            TheChessPeaDoor.id("compass_target"),
            DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    private ModComponents() {}

    public static void init() {}
}
