package com.dreamtvs.mixin.client;

import com.dreamdisplays.platform.client.display.screen.DisplayScreen;
import com.dreamdisplays.platform.client.render.screen.layer.LayerCanvas;
import com.dreamdisplays.platform.client.render.screen.surface.DisplaySurface;
import com.dreamdisplays.shared.geometry.ConformQuad;
import com.dreamtvs.client.TvSurface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.List;

/**
 * Crops the video on TVs whose glass isn't the shape of the block box (the CRT): the layer that draws the video
 * gets quads whose texture coordinates are narrowed to the part of the video that fills the glass
 * ({@link TvSurface#videoQuads}). The placeholder and subtitles keep the whole glass.
 *
 * <p>A DD client internal (1.10.13), {@code require = 0}: without it CRT video is stretched with black bars.
 */
@Pseudo
@Mixin(targets = "com.dreamdisplays.platform.client.render.screen.layer.PictureLayer", remap = false)
public abstract class PictureLayerMixin {
    @Redirect(method = "draw", require = 0, remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lcom/dreamdisplays/platform/client/render/screen/surface/DisplaySurface;getQuads()Ljava/util/List;"))
    private List<ConformQuad> dreamtvs$cropVideo(DisplaySurface surface, DisplayScreen screen, LayerCanvas canvas) {
        return TvSurface.videoQuads(surface);
    }
}
