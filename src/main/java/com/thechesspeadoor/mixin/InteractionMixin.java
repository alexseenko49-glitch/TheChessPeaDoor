package com.thechesspeadoor.mixin;

import com.thechesspeadoor.entity.boss.GiantChessMonsterEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** v5: the Giant Chess Monster's hand hit zone (a tagged vanilla interaction entity) forwards punches to the boss. */
@Mixin(Interaction.class)
public abstract class InteractionMixin {
    @Inject(method = "skipAttackInteraction", at = @At("HEAD"))
    private void thechesspeadoor$bossHand(Entity attacker, CallbackInfoReturnable<Boolean> cir) {
        Interaction self = (Interaction) (Object) this;
        if (!self.level().isClientSide() && self.getTags().contains(GiantChessMonsterEntity.HAND_TAG)) {
            GiantChessMonsterEntity.onHandAttacked(self, attacker);
        }
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void thechesspeadoor$orphanHand(CallbackInfo ci) {
        Interaction self = (Interaction) (Object) this;
        if (!self.level().isClientSide() && self.getTags().contains(GiantChessMonsterEntity.HAND_TAG)
                && !GiantChessMonsterEntity.isLiveHand(self)) {
            self.discard();
        }
    }
}
