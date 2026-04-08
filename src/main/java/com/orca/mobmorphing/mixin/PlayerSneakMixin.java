package com.orca.mobmorphing.mixin;

import com.orca.mobmorphing.MobMorphing;
import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public class PlayerSneakMixin {

    @Unique
    private boolean wasSneaking = false;

    @Inject(method = "setSneaking", at = @At("HEAD"))
    private void onSetSneaking(boolean sneaking, CallbackInfo ci) {
        Entity self = (Entity)(Object)this;
        if (self instanceof ServerPlayerEntity player) {
            if (sneaking && !wasSneaking) {
                if (MobMorphing.isMorphed(player.getUuid())) {
                    MobMorphing.handleSneakAbility(player);
                }
            }
            wasSneaking = sneaking;
        }
    }
}
