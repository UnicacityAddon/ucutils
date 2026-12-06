package de.rettichlp.ucutils.mixin;

import net.minecraft.client.gui.components.Button.Builder;
import net.minecraft.client.gui.screens.dialog.DialogControlSet;
import net.minecraft.client.gui.screens.dialog.DialogScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.dialog.ActionButton;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import static de.rettichlp.ucutils.UCUtils.LOGGER;
import static de.rettichlp.ucutils.UCUtils.storage;
import static java.lang.String.format;

@Mixin(DialogControlSet.class)
public abstract class DialogControlSetMixin {

    @Shadow
    @Final
    private DialogScreen<?> screen;

    @Inject(method = "createActionButton", at = @At("HEAD"))
    private void ucutils$createActionButtonHead(@NotNull ActionButton actionButton,
                                                CallbackInfoReturnable<Builder> cir) {
        if (!storage.isUnicaCity()) {
            return;
        }

        String label = actionButton.button().label().getString();
        String tooltip = actionButton.button().tooltip().map(Component::getString).orElse("-");

        LOGGER.debug("[dialog] title='{}' | button label='{}' (escaped='{}') | tooltip='{}' | action={}",
                this.screen.getTitle().getString(),
                label,
                escape(label),
                tooltip,
                actionButton.action().map(Object::toString).orElse("-"));
    }

    @Unique
    private static @NonNull String escape(@NotNull String text) {
        StringBuilder stringBuilder = new StringBuilder();
        text.codePoints().forEach(codePoint -> {
            if (codePoint >= 0x20 && codePoint < 0x7F) {
                stringBuilder.appendCodePoint(codePoint);
            } else {
                stringBuilder.append(format("\\u{%X}", codePoint));
            }
        });
        return stringBuilder.toString();
    }
}
