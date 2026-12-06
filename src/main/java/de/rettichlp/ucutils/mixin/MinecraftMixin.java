package de.rettichlp.ucutils.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import static de.rettichlp.ucutils.UCUtils.commandService;
import static de.rettichlp.ucutils.UCUtils.storage;
import static de.rettichlp.ucutils.UCUtils.vehicleService;
import static java.lang.System.currentTimeMillis;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {

    @Unique
    private static final long SIREN_DOUBLE_HIT_MILLIS = 500;

    @Unique
    private long lastHitInCar = 0;

    @Inject(method = "startAttack", at = @At("HEAD"))
    private void ucutils$startAttackHead(CallbackInfoReturnable<Boolean> cir) {
        if (!storage.isUnicaCity()) {
            return;
        }

        // only the driver seat carries the car model
        boolean isDriver = vehicleService.getCurrentVehicle().flatMap(vehicleService::getCarModelId).isPresent();
        if (!isDriver) {
            this.lastHitInCar = 0;
            return;
        }

        // hitting in a car honks, hitting twice in a short time activates the siren
        long now = currentTimeMillis();
        if (now - this.lastHitInCar < SIREN_DOUBLE_HIT_MILLIS) {
            this.lastHitInCar = 0;
            commandService.sendCommand("sirene");
        } else {
            this.lastHitInCar = now;
        }
    }
}
