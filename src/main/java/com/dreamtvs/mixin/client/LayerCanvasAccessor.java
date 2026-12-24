package com.dreamtvs.mixin.client;

import com.dreamdisplays.platform.client.render.screen.ScreenPlacement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Where DD is drawing the current screen, for the CRT overlay ({@code CrtOverlay}). DD client internals (1.10.13). */
@Pseudo
@Mixin(targets = "com.dreamdisplays.platform.client.render.screen.layer.LayerCanvas", remap = false)
public interface LayerCanvasAccessor {
    @Accessor(value = "placement", remap = false)
    ScreenPlacement dreamtvs$placement();

    /** How far off the screen's surface DD draws in this pass, in blocks. */
    @Accessor(value = "clearance", remap = false)
    float dreamtvs$clearance();
}
