package de.rettichlp.ucutils.mixin;

import net.minecraft.client.gui.screens.dialog.DialogScreen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.HoverEvent.ShowText;
import net.minecraft.network.chat.Style;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.dialog.body.PlainMessage;
import org.jspecify.annotations.NonNull;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import static de.rettichlp.ucutils.UCUtils.LOGGER;
import static de.rettichlp.ucutils.UCUtils.storage;
import static de.rettichlp.ucutils.UCUtils.vehicleService;
import static net.minecraft.network.chat.Style.EMPTY;

@Mixin(DialogScreen.class)
public abstract class DialogScreenMixin {

    @Shadow
    @Final
    private Dialog dialog;

    @Inject(method = "init()V", at = @At("TAIL"))
    private void ucutils$initTail(CallbackInfo ci) {
        if (!storage.isUnicaCity()) {
            return;
        }

        LOGGER.debug("[dialog] type={}", this.dialog.getClass().getSimpleName());

        // clickable text components inside the body (used by dialogs that draw their own buttons with textures)
        Map<String, ClickEvent> clickEventsByHoverTitle = new LinkedHashMap<>();
        Collection<String> plainTexts = new ArrayList<>();
        this.dialog.common().body().stream()
                .filter(PlainMessage.class::isInstance)
                .map(PlainMessage.class::cast)
                .forEach(plainMessage -> plainMessage.contents().visit((style, text) -> {
                    ClickEvent clickEvent = style.getClickEvent();
                    if (clickEvent != null) {
                        clickEventsByHoverTitle.putIfAbsent(getHoverTitle(style), clickEvent);
                    } else if (text.codePoints().anyMatch(Character::isLetter)) {
                        plainTexts.add(text);
                    }
                    return Optional.empty();
                }, EMPTY));

        LOGGER.debug("[dialog] texts {}", plainTexts);

        clickEventsByHoverTitle.forEach((hoverTitle, clickEvent) ->
                LOGGER.debug("[dialog] clickable '{}' -> {}", hoverTitle, clickEvent));

        // let the car logic click its buttons if this is the car menu
        boolean carMenu = clickEventsByHoverTitle.containsKey("Motor an") || clickEventsByHoverTitle.containsKey("Motor aus");
        if (carMenu) {
            // the status line of the menu ("Motor aus | Off..") contains whether the car is open, text is cut by the server
            plainTexts.stream()
                    .filter(plainText -> plainText.startsWith("Motor"))
                    .findFirst()
                    .ifPresent(statusText -> storage.setCarLocked(!statusText.contains("Off")));

            vehicleService.handleCarMenuOpened((DialogScreen<?>) (Object) this, clickEventsByHoverTitle);
        }
    }

    @Unique
    private static String getHoverTitle(@NonNull Style style) {
        if (style.getHoverEvent() instanceof ShowText(net.minecraft.network.chat.Component value)) {
            return value.getString().lines().findFirst().orElse("");
        }

        return "";
    }
}
