package de.rettichlp.ucutils.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NonNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

import static de.rettichlp.ucutils.UCUtils.commandService;
import static de.rettichlp.ucutils.UCUtils.storage;
import static net.minecraft.world.item.Items.GLASS_BOTTLE;

@Mixin(MultiPlayerGameMode.class)
public class MultiPlayerGameModeMixin {

    @Unique
    private final static List<Vec3> SHOP_LOCATIONS = List.of(
            new Vec3(47, 69, 203),
            new Vec3(1027, 69, 275)
    );

    @Inject(method = "dropItem", at = @At("HEAD"), cancellable = true)
    private void ucutils$dropItemHead(LocalPlayer player, boolean all, CallbackInfo ci) {
        if (!storage.isUnicaCity()) {
            return;
        }

        ItemStack selectedItem = player.getInventory().getSelectedItem();

        if (selectedItem.is(GLASS_BOTTLE) && isNearShop(player)) {
            // cancel drop
            ci.cancel();

            // execute command
            commandService.sendCommand("sell pfand");
        }
    }

    @Unique
    private boolean isNearShop(@NonNull LocalPlayer localPlayer) {
        Vec3 position = localPlayer.position();
        return SHOP_LOCATIONS.stream().anyMatch(blockPos -> position.closerThan(blockPos, 3));
    }
}
