package com.dreamtvs.mixin.client;

import com.dreamdisplays.platform.client.display.screen.DisplayScreen;
import com.dreamdisplays.platform.client.render.screen.DisplayPass;
import com.dreamdisplays.platform.client.render.screen.QuadBatch;
import com.dreamdisplays.platform.client.render.screen.draw.DrawTarget;
import com.dreamdisplays.platform.client.render.screen.surface.DisplaySurface;
import com.dreamtvs.client.CrtOverlay;
import com.dreamtvs.client.TvSurface;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Dream Displays draws a flat screen on the front face of its block box. Our TVs' glass sits behind that face and
 * may cover only part of it, so for our screens DD gets the glass to draw on instead ({@link TvSurface}). The CRT
 * overlay is drawn right after DD's pictures, to the same target ({@link CrtOverlay}).
 *
 * <p>This targets DD client internals (1.10.13). If they change, the redirects just don't apply
 * ({@code require = 0}): the picture floats a few pixels in front of the panel, and CRTs show a plain picture.
 */
@Pseudo
@Mixin(targets = "com.dreamdisplays.platform.client.render.screen.ScreenRenderer", remap = false)
public abstract class ScreenRendererMixin {
    @Redirect(method = "collect", require = 0, remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lcom/dreamdisplays/platform/client/render/screen/surface/DisplaySurface$Companion;of(Lcom/dreamdisplays/platform/client/display/screen/DisplayScreen;)Lcom/dreamdisplays/platform/client/render/screen/surface/DisplaySurface;"))
    private DisplaySurface dreamtvs$ourGlass(DisplaySurface.Companion surfaces, DisplayScreen screen, Camera camera, DisplayPass pass) {
        return TvSurface.of(screen, surfaces.of(screen), camera);
    }

    /** There are several {@code render} methods, and a plain name would only match the first: hence the {@code *}. */
    @Redirect(method = "render*", require = 0, remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lcom/dreamdisplays/platform/client/render/screen/QuadBatch;flush(Lcom/dreamdisplays/platform/client/render/screen/draw/DrawTarget;)V"))
    private void dreamtvs$overlayAfterPictures(QuadBatch pictures, DrawTarget target) {
        pictures.flush(target);
        CrtOverlay.flush(target);
    }
}
