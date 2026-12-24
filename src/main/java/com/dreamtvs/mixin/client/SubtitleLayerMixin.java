package com.dreamtvs.mixin.client;

import com.dreamdisplays.platform.client.display.screen.DisplayScreen;
import com.dreamdisplays.platform.client.render.screen.layer.LayerCanvas;
import com.dreamtvs.client.CrtOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * DD runs its subtitle layer last on every screen it draws, whether there are subtitles or not, so this is where
 * a CRT adds its overlay ({@link CrtOverlay}). A DD client internal (1.10.13), {@code require = 0}: without it
 * CRTs show a plain picture.
 */
@Pseudo
@Mixin(targets = "com.dreamdisplays.platform.client.render.screen.layer.SubtitleLayer", remap = false)
public abstract class SubtitleLayerMixin {
    @Inject(method = "draw", at = @At("HEAD"), require = 0, remap = false)
    private void dreamtvs$addOverlay(DisplayScreen screen, LayerCanvas canvas, CallbackInfo ci) {
        CrtOverlay.add(canvas);
    }
}
