package de.rettichlp.ucutils.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.saveddata.maps.MapId;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.InputStream;
import java.nio.file.Path;

import static com.mojang.blaze3d.platform.NativeImage.read;
import static de.rettichlp.ucutils.UCUtils.LOGGER;
import static de.rettichlp.ucutils.UCUtils.MOD_ID;
import static de.rettichlp.ucutils.UCUtils.storage;
import static java.nio.file.Files.newInputStream;
import static net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED;
import static net.minecraft.resources.Identifier.fromNamespaceAndPath;

@Mixin(Hud.class)
public abstract class HudMixin {

    @Unique
    private static final Identifier CAPTCHA_IDENTIFIER = fromNamespaceAndPath(MOD_ID, "captcha");

    @Unique
    private MapId loadedCaptchaMap;

    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void ucutils$extractChatTail(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        MapId captchaMap = storage.getCaptchaMap();
        if (captchaMap == null) {
            this.loadedCaptchaMap = null;
            return;
        }

        if (!captchaMap.equals(this.loadedCaptchaMap)) {
            NativeImage nativeImage;
            try (InputStream is = newInputStream(Path.of("screenshots/ucutils/captcha.png"))) {
                nativeImage = read(is);
            } catch (Exception e) {
                LOGGER.error("Failed to read captcha image", e);
                return;
            }

            AbstractTexture texture = new DynamicTexture(() -> "captcha", nativeImage);
            this.minecraft.getTextureManager().register(CAPTCHA_IDENTIFIER, texture);
            this.loadedCaptchaMap = captchaMap;
        }

        int side = graphics.guiWidth() / 4;
        int x = graphics.guiWidth() / 2 - side / 2;
        int y = graphics.guiHeight() / 4 - side / 2;

        graphics.blit(GUI_TEXTURED, CAPTCHA_IDENTIFIER, x, y, 0, 0, side, side, side, side);
    }
}
