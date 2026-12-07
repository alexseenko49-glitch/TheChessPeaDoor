package com.thechesspeadoor.world.gen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;

/**
 * v5 {@code thechesspeadoor:chess_spire}: a giant chess-piece statue (pawn / rook / bishop) built of stacked discs, used
 * for the realm's chess-piece spires (20-40 blocks), the Ladvosye rook-tower pillars and the Posland pawn statues.
 * Config: {@code piece} ("pawn", "rook", "bishop" or "random"), {@code height}, {@code material}, {@code accent}.
 */
public class ChessSpireFeature extends Feature<ChessSpireFeature.Config> {
    public record Config(String piece, IntProvider height, BlockStateProvider material, BlockStateProvider accent)
            implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("piece").forGetter(Config::piece),
                IntProvider.codec(4, 64).fieldOf("height").forGetter(Config::height),
                BlockStateProvider.CODEC.fieldOf("material").forGetter(Config::material),
                BlockStateProvider.CODEC.fieldOf("accent").forGetter(Config::accent)
        ).apply(i, Config::new));
    }

    public ChessSpireFeature() {
        super(Config.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource random = ctx.random();
        Config cfg = ctx.config();
        BlockPos origin = ctx.origin();
        BlockState ground = level.getBlockState(origin.below());
        if (ground.isAir() || !ground.getFluidState().isEmpty()) return false;
        String piece = cfg.piece();
        if (piece.equals("random")) piece = switch (random.nextInt(3)) {
            case 0 -> "pawn";
            case 1 -> "rook";
            default -> "bishop";
        };
        int h = cfg.height().sample(random);
        if (origin.getY() + h >= level.getMaxY() - 2) return false;
        float s = h / 30.0F;
        float rot = random.nextFloat() * Mth.TWO_PI;
        // anchor: fill a few blocks below the base where the cell edge drops away
        for (int dy = 1; dy <= 6; dy++) {
            int r = Math.max(1, Math.round(3.6F * s));
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx * dx + dz * dz > r * r) continue;
                    BlockPos p = origin.offset(dx, -dy, dz);
                    if (level.getBlockState(p).canBeReplaced()) setBlock(level, p, cfg.material().getState(random, p));
                }
            }
        }
        for (int y = 0; y < h; y++) {
            float t = (y + 0.5F) / h;
            float r;
            boolean accent = false;
            boolean ring = false; // only the rim of the disc (rook cup, crenellations)
            switch (piece) {
                case "rook" -> {
                    if (t < 0.07F) r = 4.5F * s;
                    else if (t < 0.12F) { r = 3.8F * s; accent = true; }
                    else if (t < 0.78F) r = 3.0F * s;
                    else if (t < 0.84F) { r = 3.6F * s; accent = true; }
                    else { r = 4.0F * s; ring = t > 0.92F; }
                }
                case "bishop" -> {
                    if (t < 0.07F) r = 4.0F * s;
                    else if (t < 0.12F) { r = 3.3F * s; accent = true; }
                    else if (t < 0.55F) r = Mth.lerp((t - 0.12F) / 0.43F, 2.4F, 1.4F) * s;
                    else if (t < 0.60F) { r = 2.7F * s; accent = true; }
                    else {
                        float u = (t - 0.60F) / 0.40F; // mitre: swell then taper to a point
                        r = (u < 0.45F ? Mth.lerp(u / 0.45F, 1.6F, 2.5F) : Mth.lerp((u - 0.45F) / 0.55F, 2.5F, 0.4F)) * s;
                        accent = u > 0.92F;
                    }
                }
                default -> { // pawn
                    if (t < 0.08F) r = 4.2F * s;
                    else if (t < 0.14F) { r = 3.4F * s; accent = true; }
                    else if (t < 0.56F) r = Mth.lerp((t - 0.14F) / 0.42F, 2.6F, 1.5F) * s;
                    else if (t < 0.62F) { r = 2.8F * s; accent = true; }
                    else {
                        float c = 0.81F, rad = 0.19F;
                        float d = (t - c) / rad;
                        r = d >= 1.0F ? 0.0F : (float) Math.sqrt(Math.max(0.0F, 1.0F - d * d)) * rad * h * 0.95F;
                        if (t < 0.64F) r = Math.max(r, 1.2F * s);
                    }
                }
            }
            if (r < 0.5F) continue;
            int ir = (int) Math.ceil(r);
            for (int dx = -ir; dx <= ir; dx++) {
                for (int dz = -ir; dz <= ir; dz++) {
                    float d2 = dx * dx + dz * dz;
                    if (d2 > r * r) continue;
                    if (ring && d2 < (r - 1.4F) * (r - 1.4F)) continue;
                    if (ring && t > 0.96F) {
                        // crenellations: gaps every 45 degrees
                        double a = Math.atan2(dz, dx) + rot;
                        if (((int) Math.floor(a / (Math.PI / 4.0)) & 1) == 0) continue;
                    }
                    if (piece.equals("bishop") && t > 0.74F && t < 0.88F) {
                        // the mitre's slit
                        double a = dx * Math.cos(rot) + dz * Math.sin(rot);
                        if (Math.abs(a) < 0.6 && dx * Math.sin(rot) - dz * Math.cos(rot) > 0) continue;
                    }
                    BlockPos p = origin.offset(dx, y, dz);
                    BlockState st = (accent ? cfg.accent() : cfg.material()).getState(random, p);
                    setBlock(level, p, st);
                }
            }
        }
        return true;
    }
}
