package de.rettichlp.ucutils.mixin;

import net.minecraft.client.renderer.entity.ArmorStandRenderer;
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static de.rettichlp.ucutils.UCUtils.configuration;
import static de.rettichlp.ucutils.UCUtils.player;
import static de.rettichlp.ucutils.UCUtils.storage;
import static de.rettichlp.ucutils.common.services.VehicleService.CAR_SYMBOL;

@Mixin(ArmorStandRenderer.class)
public abstract class ArmorStandRendererMixin {

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/decoration/ArmorStand;Lnet/minecraft/client/renderer/entity/state/ArmorStandRenderState;F)V",
            at = @At("TAIL"))
    private void ucutils$extractRenderStateTail(ArmorStand entity, ArmorStandRenderState state, float partialTicks, CallbackInfo ci) {
        if (!storage.isUnicaCity()) {
            return;
        }

        if (!configuration.getOptions().car().highlight()) {
            return;
        }

        if (entity.isRemoved() || entity.getPassengers().contains(player) || !entity.equals(storage.getLastCarRootEntity())) {
            return;
        }

        state.nameTag = CAR_SYMBOL;
        state.nameTagAttachment = new Vec3(0, entity.getBbHeight() + 1, 0);
    }
}
