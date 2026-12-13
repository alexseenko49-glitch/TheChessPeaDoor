package com.thechesspeadoor.entity.army;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.Nullable;

/**
 * v8 (ARCHITECTURE.md §51) persistent state of an owner's base building job: the crown base, whether the captured
 * castle is being rebuilt in white, and the house queue. The block-by-block work lives in {@link BaseBuilder}.
 */
public final class BaseBuild {
    public static final Codec<BaseBuild> CODEC = RecordCodecBuilder.create(i -> i.group(
            Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(b -> b.dimension),
            BlockPos.CODEC.fieldOf("base").forGetter(b -> b.base),
            Codec.BOOL.optionalFieldOf("rebuild", false).forGetter(b -> b.rebuild),
            BoundingBox.CODEC.optionalFieldOf("box").forGetter(b -> Optional.ofNullable(b.rebuildBox)),
            Codec.INT.optionalFieldOf("houses_queued", 0).forGetter(b -> b.housesQueued),
            Codec.INT.optionalFieldOf("houses_built", 0).forGetter(b -> b.housesBuilt),
            BlockPos.CODEC.optionalFieldOf("house").forGetter(b -> Optional.ofNullable(b.house)),
            Codec.INT.optionalFieldOf("house_facing", 2).forGetter(b -> b.houseFacing),
            Codec.BOOL.optionalFieldOf("house_bed", false).forGetter(b -> b.houseBed),
            Codec.INT.optionalFieldOf("converted", 0).forGetter(b -> b.converted),
            BoundingBox.CODEC.optionalFieldOf("wall_box").forGetter(b -> Optional.ofNullable(b.wallBox)),
            Codec.INT.optionalFieldOf("wall_progress", 0).forGetter(b -> b.wallProgress)
    ).apply(i, BaseBuild::new));

    public final ResourceKey<Level> dimension;
    public final BlockPos base;
    public boolean rebuild;
    @Nullable
    public BoundingBox rebuildBox;
    public int housesQueued;
    public int housesBuilt;
    /** Origin of the house being built (paid for), or null. */
    @Nullable
    public BlockPos house;
    public int houseFacing;
    public boolean houseBed;
    public int converted;
    /** v9 §61 «Расширить замок»: the outer wall ring being built (box of the extended castle) and the column reached. */
    @Nullable
    public BoundingBox wallBox;
    public int wallProgress;

    public BaseBuild(ResourceKey<Level> dimension, BlockPos base) {
        this.dimension = dimension;
        this.base = base.immutable();
    }

    private BaseBuild(ResourceKey<Level> dimension, BlockPos base, boolean rebuild, Optional<BoundingBox> box, int housesQueued,
                      int housesBuilt, Optional<BlockPos> house, int houseFacing, boolean houseBed, int converted,
                      Optional<BoundingBox> wallBox, int wallProgress) {
        this(dimension, base);
        this.rebuild = rebuild;
        this.rebuildBox = box.orElse(null);
        this.housesQueued = housesQueued;
        this.housesBuilt = housesBuilt;
        this.house = house.orElse(null);
        this.houseFacing = houseFacing;
        this.houseBed = houseBed;
        this.converted = converted;
        this.wallBox = wallBox.orElse(null);
        this.wallProgress = wallProgress;
    }

    /** Anything left to do? */
    public boolean active() { return rebuild || housesQueued > 0 || house != null; }
}
