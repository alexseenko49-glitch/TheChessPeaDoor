package com.thechesspeadoor.mixin;

import com.thechesspeadoor.entity.ChessMonsterEntity;
import com.thechesspeadoor.game.ChessGameManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** While a player is playing chess, no mob may target them. */
@Mixin(Mob.class)
public abstract class MobMixin {
    @ModifyVariable(method = "setTarget", at = @At("HEAD"), argsOnly = true)
    private LivingEntity thechesspeadoor$protectChessPlayer(LivingEntity target) {
        if (target instanceof ServerPlayer player && !((Object) this instanceof ChessMonsterEntity)
                && ChessGameManager.isInGame(player)) {
            return null;
        }
        return target;
    }
}
