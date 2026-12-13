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

    /**
     * v8 (§51): the castle a {@code black_crown} was taken from (set when a castle King drops it). Right-clicking one's
     * own tamed White King with such a crown captures that castle.
     */
    public record CrownCastle(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension,
                              net.minecraft.world.level.levelgen.structure.BoundingBox box, net.minecraft.core.BlockPos center) {
        public static final Codec<CrownCastle> CODEC = RecordCodecBuilder.create(i -> i.group(
                net.minecraft.world.level.Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(CrownCastle::dimension),
                net.minecraft.world.level.levelgen.structure.BoundingBox.CODEC.fieldOf("box").forGetter(CrownCastle::box),
                net.minecraft.core.BlockPos.CODEC.fieldOf("center").forGetter(CrownCastle::center)
        ).apply(i, CrownCastle::new));
        private static final StreamCodec<ByteBuf, net.minecraft.world.level.levelgen.structure.BoundingBox> BOX_STREAM = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, net.minecraft.world.level.levelgen.structure.BoundingBox::minX,
                ByteBufCodecs.VAR_INT, net.minecraft.world.level.levelgen.structure.BoundingBox::minY,
                ByteBufCodecs.VAR_INT, net.minecraft.world.level.levelgen.structure.BoundingBox::minZ,
                ByteBufCodecs.VAR_INT, net.minecraft.world.level.levelgen.structure.BoundingBox::maxX,
                ByteBufCodecs.VAR_INT, net.minecraft.world.level.levelgen.structure.BoundingBox::maxY,
                ByteBufCodecs.VAR_INT, net.minecraft.world.level.levelgen.structure.BoundingBox::maxZ,
                net.minecraft.world.level.levelgen.structure.BoundingBox::new);
        public static final StreamCodec<ByteBuf, CrownCastle> STREAM_CODEC = StreamCodec.composite(
                net.minecraft.resources.ResourceKey.streamCodec(net.minecraft.core.registries.Registries.DIMENSION), CrownCastle::dimension,
                BOX_STREAM, CrownCastle::box,
                net.minecraft.core.BlockPos.STREAM_CODEC, CrownCastle::center,
                CrownCastle::new);
    }

    public static final DataComponentType<CrownCastle> CROWN_CASTLE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
            TheChessPeaDoor.id("crown_castle"),
            DataComponentType.<CrownCastle>builder().persistent(CrownCastle.CODEC).networkSynchronized(CrownCastle.STREAM_CODEC).build());

    /** v9 §59: the army member a {@code room_divider} marks a room for. CONTRACT id {@code thechesspeadoor:room_target}. */
    public record RoomTarget(java.util.UUID entity, String name) {
        public static final Codec<RoomTarget> CODEC = RecordCodecBuilder.create(i -> i.group(
                net.minecraft.core.UUIDUtil.CODEC.fieldOf("entity").forGetter(RoomTarget::entity),
                Codec.STRING.fieldOf("name").forGetter(RoomTarget::name)
        ).apply(i, RoomTarget::new));
        public static final StreamCodec<ByteBuf, RoomTarget> STREAM_CODEC = StreamCodec.composite(
                net.minecraft.core.UUIDUtil.STREAM_CODEC, RoomTarget::entity,
                ByteBufCodecs.STRING_UTF8, RoomTarget::name,
                RoomTarget::new);
    }

    public static final DataComponentType<RoomTarget> ROOM_TARGET = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
            TheChessPeaDoor.id("room_target"),
            DataComponentType.<RoomTarget>builder().persistent(RoomTarget.CODEC).networkSynchronized(RoomTarget.STREAM_CODEC).build());

    /** v9 §59: corner A of the room being marked with a {@code room_divider}. */
    public static final DataComponentType<net.minecraft.core.BlockPos> ROOM_CORNER = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
            TheChessPeaDoor.id("room_corner"),
            DataComponentType.<net.minecraft.core.BlockPos>builder().persistent(net.minecraft.core.BlockPos.CODEC)
                    .networkSynchronized(net.minecraft.core.BlockPos.STREAM_CODEC).build());

    private ModComponents() {}

    public static void init() {}
}
