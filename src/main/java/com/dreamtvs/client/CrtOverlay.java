package com.dreamtvs.client;

import com.dreamdisplays.platform.client.render.screen.QuadBatch;
import com.dreamdisplays.platform.client.render.screen.draw.DrawTarget;
import com.dreamdisplays.platform.client.render.screen.layer.LayerCanvas;
import com.dreamtvs.DreamTvs;
import com.dreamtvs.config.DreamTvsClientConfig;
import com.dreamtvs.mixin.client.LayerCanvasAccessor;
import com.dreamtvs.screen.ScreenKind;
import net.minecraft.resources.ResourceLocation;
//? if >=26.1 {
/*import com.dreamdisplays.libs.kotlin.jvm.functions.Function2;
import com.dreamdisplays.platform.client.compat.render.draw.SubmitTarget;
import com.dreamtvs.mixin.client.SubmitTargetAccessor;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
*///?}
//? if >=1.21.11 {
/*import com.dreamdisplays.platform.client.render.types.DisplayRenderTypes;
import net.minecraft.client.renderer.rendertype.RenderType;
*///?} else {
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;
//?}

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Client only. The CRT look, drawn over the Dream Displays picture on CRT TVs: one translucent texture with the
 * phosphor glow, aperture grille, scanlines, darkened edges, glass glare and the curved edge of the tube, and
 * under it a soft bar of light that rolls slowly down the screen.
 *
 * <p>Players can turn it off in the settings ({@code crtOverlay} in the client config).
 *
 * <p>While DD collects a frame's screens, each CRT adds its glass to a batch of our own ({@link #add}). DD groups
 * quads by render type, not by screen, so the overlay can't share DD's batch: another TV's picture could be drawn
 * over it. Ours is handed to the same target straight after DD's ({@link #flush}), in every pass DD draws, so the
 * overlay goes wherever the picture goes, shader packs included.
 *
 * <p>Built on DD client internals (1.10.13); if they change, the overlay switches itself off and CRTs show a plain
 * picture.
 */
public final class CrtOverlay {
    private static final ResourceLocation TEXTURE = DreamTvs.id("textures/effect/crt_overlay.png");
    private static final ResourceLocation BAND = DreamTvs.id("textures/effect/crt_band.png");
    /** The rolling bar: its height as a share of the tube, and how long one pass takes. */
    private static final float BAND_HEIGHT = 0.22F;
    private static final long BAND_PERIOD_MS = 9000L;
    /** How far in front of the picture the overlay sits, in blocks. Less than DD's subtitle lift. */
    private static final float LIFT = 0.003F;
    private static final int WHITE = 0xFFFFFF;

    private static final Map<ResourceLocation, RenderType> TYPES = new HashMap<>();
    private static QuadBatch batch;
    private static boolean broken;

    private CrtOverlay() {}

    /** After DD has added a screen's picture to its batch, on the canvas it used. */
    public static void add(LayerCanvas canvas) {
        if (broken) return;
        try {
            if (!(canvas.getSurface() instanceof TvSurface tv) || tv.kind() != ScreenKind.CRT) return;
            if (!DreamTvsClientConfig.get().crtOverlay) return;
            if (batch == null) batch = new QuadBatch();

            // The rolling bar first, so the tube's edge in the main texture covers its ends.
            float travel = 1F + BAND_HEIGHT;
            float phase = (System.currentTimeMillis() % BAND_PERIOD_MS) / (float) BAND_PERIOD_MS;
            float top = 1F + BAND_HEIGHT - phase * (travel + BAND_HEIGHT); // from above the tube to below it
            float y1 = Math.min(1F, top);
            float y0 = Math.max(0F, top - BAND_HEIGHT);
            if (y1 > y0) {
                // v runs 0 at the bar's top to 1 at its bottom; clipped where the bar leaves the tube.
                emit(canvas, BAND, tv, y0, y1, (top - y0) / BAND_HEIGHT, (top - y1) / BAND_HEIGHT);
            }
            emit(canvas, TEXTURE, tv, 0F, 1F, 1F, 0F);
        } catch (Throwable t) {
            fail(t);
        }
    }

    private static void emit(LayerCanvas canvas, ResourceLocation texture, TvSurface tv, float y0, float y1, float v0, float v1) {
        LayerCanvasAccessor at = (LayerCanvasAccessor) (Object) canvas;
        at.dreamtvs$placement().emit(batch, TYPES.computeIfAbsent(texture, CrtOverlay::type),
                List.of(tv.strip(y0, y1, v0, v1)), at.dreamtvs$clearance() + LIFT, WHITE, false, 0F, 0F, 1F, 1F);
    }

    /** After DD has drawn its pictures to {@code target}: draws every overlay added since the last call. */
    public static void flush(DrawTarget target) {
        if (broken || batch == null) return;
        try {
            batch.flush(onTop(target));
        } catch (Throwable t) {
            fail(t);
        }
    }

    private static void fail(Throwable t) {
        broken = true;
        DreamTvs.LOGGER.warn("Dream Displays client internals changed; the CRT overlay is off", t);
    }

    /**
     * A target that draws over what {@code target} already has. DD's own keep the order they're given, except on
     * 26.x, where pictures go to the game's draw list: draws of different render types come out of that in no fixed
     * order. The list has numbered orders, drawn one after the other, so each of ours goes into the next one.
     */
    private static DrawTarget onTop(DrawTarget target) {
        //? if >=26.1 {
        /*if (target instanceof SubmitTarget) {
            SubmitTargetAccessor submit = (SubmitTargetAccessor) (Object) target;
            return new OrderedTarget(submit.dreamtvs$stack(), submit.dreamtvs$collector());
        }
        *///?}
        return target;
    }

    //? if >=26.1 {
    /*private static final class OrderedTarget implements DrawTarget {
        private final PoseStack stack;
        private final SubmitNodeCollector collector;
        /^* DD's pictures are in order 0. ^/
        private int order;

        OrderedTarget(PoseStack stack, SubmitNodeCollector collector) {
            this.stack = stack;
            this.collector = collector;
        }

        @Override
        @SuppressWarnings({"rawtypes", "unchecked"})
        public void draw(RenderType type, Function2 append) {
            collector.order(++order).submitCustomGeometry(stack, type, (pose, out) -> append.invoke(pose, out));
        }

        @Override
        public void finish() {}
    }
    *///?}

    /**
     * From 1.21.11 on this is the type DD draws its own pictures and subtitles with: unlit, translucent, and known
     * to shader packs and to the game's transparency pass as one of DD's.
     *
     * <p>DD's type for 1.21.1 is opaque, so there it is a translucent copy: the plain position-texture-colour
     * shader, no culling, and the same polygon offset, so the overlay still wins against the picture under it.
     */
    private static RenderType type(ResourceLocation texture) {
        //? if >=1.21.11 {
        /*return DisplayRenderTypes.INSTANCE.unlit("dreamtvs-crt", texture);
        *///?} else {
        return new RenderType("dreamtvs_crt_" + texture.getPath(), DefaultVertexFormat.POSITION_TEX_COLOR,
                VertexFormat.Mode.QUADS, 256, false, false,
                () -> {
                    RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
                    RenderSystem.setShaderTexture(0, texture);
                    RenderSystem.enableBlend();
                    RenderSystem.defaultBlendFunc();
                    RenderSystem.enableDepthTest();
                    RenderSystem.depthMask(false);
                    RenderSystem.disableCull();
                    RenderSystem.polygonOffset(-1F, -10F);
                    RenderSystem.enablePolygonOffset();
                },
                () -> {
                    RenderSystem.polygonOffset(0F, 0F);
                    RenderSystem.disablePolygonOffset();
                    RenderSystem.enableCull();
                    RenderSystem.depthMask(true);
                    RenderSystem.disableBlend();
                }) {};
        //?}
    }
}
