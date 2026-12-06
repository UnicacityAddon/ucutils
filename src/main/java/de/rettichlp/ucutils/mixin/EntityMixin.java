package de.rettichlp.ucutils.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static de.rettichlp.ucutils.UCUtils.configuration;
import static de.rettichlp.ucutils.UCUtils.player;
import static de.rettichlp.ucutils.UCUtils.storage;
import static de.rettichlp.ucutils.UCUtils.utilService;
import static de.rettichlp.ucutils.UCUtils.vehicleService;
import static de.rettichlp.ucutils.common.services.VehicleService.CAR_MENU_LOCK_BUTTON;
import static de.rettichlp.ucutils.common.services.VehicleService.CAR_MENU_START_BUTTON;

@Mixin(Entity.class)
public abstract class EntityMixin {

    @Inject(method = "startRiding(Lnet/minecraft/world/entity/Entity;ZZ)Z", at = @At("RETURN"))
    private void ucutils$startRidingReturn(Entity entityToRide,
                                           boolean force,
                                           boolean sendEventAndTriggers,
                                           @NotNull CallbackInfoReturnable<Boolean> cir) {
        if (!storage.isUnicaCity()) {
            return;
        }

        // only for successful start riding
        if (!cir.getReturnValue()) {
            return;
        }

        Entity self = (Entity) (Object) this;
        if (self.equals(player) && entityToRide instanceof ArmorStand) {
            // the player is the first passenger of the armor stand, so the car model passengers are added after the
            // player started riding and must be waited for
            utilService.delayedAction(() -> handlePotentialCarEntered(entityToRide), 300);
        }
    }

    @Unique
    private void handlePotentialCarEntered(Entity entityToRide) {
        Entity playerVehicle = player.getVehicle();
        if (entityToRide == null || playerVehicle == null) {
            return;
        }

        if (!entityToRide.equals(playerVehicle)) {
            return;
        }

        // check if it is car
        Optional<String> optionalCarModelId = vehicleService.getCarModelId(entityToRide);
        if (optionalCarModelId.isEmpty()) {
            return;
        }

        storage.setLastCarRootEntity(entityToRide);

        List<String> carMenuButtonsToClick = new ArrayList<>();

        if (configuration.getOptions().car().automatedStart()) {
            carMenuButtonsToClick.add(CAR_MENU_START_BUTTON);
        }

        // lock the car if not already locked
        if (!storage.isCarLocked() && configuration.getOptions().car().automatedLock()) {
            carMenuButtonsToClick.add(CAR_MENU_LOCK_BUTTON);
        }

        if (!carMenuButtonsToClick.isEmpty()) {
            vehicleService.openCarMenuAndClick(carMenuButtonsToClick);
        }
    }
}
