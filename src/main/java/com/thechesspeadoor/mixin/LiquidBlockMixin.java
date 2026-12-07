package com.thechesspeadoor.mixin;

import com.thechesspeadoor.world.ChessPortalFrame;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * v4: every placed water block (bucket, dispenser, spreading/flowing water) checks whether it completed the water
 * in the 2x2 hole of an oak-log ring - then the water becomes a Chess Realm portal (ARCHITECTURE.md section 28).
 */
@Mixin(LiquidBlock.class)
public abstract class LiquidBlockMixin {
    @Inject(method = "onPlace", at = @At("TAIL"))
    private void thechesspeadoor$chessPortal(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved, CallbackInfo ci) {
        if (!level.isClientSide()) ChessPortalFrame.onWaterPlaced(level, pos, level.getBlockState(pos));
    }
}
