package com.dreamtvs.client;

import com.dreamdisplays.api.display.geometry.DisplayBox;
import com.dreamdisplays.api.display.geometry.DisplayTransform;
import com.dreamdisplays.api.display.geometry.Vector3;
import com.dreamdisplays.platform.client.compat.render.view.CameraCompatKt;
import com.dreamdisplays.platform.client.display.placement.MovedDisplays;
import com.dreamdisplays.platform.client.display.screen.DisplayScreen;
import com.dreamdisplays.platform.client.render.screen.surface.ClipCache;
import com.dreamdisplays.platform.client.render.screen.surface.ClipSlot;
import com.dreamdisplays.platform.client.render.screen.surface.DisplaySurface;
import com.dreamdisplays.shared.geometry.ConformQuad;
import com.dreamdisplays.shared.geometry.ConformVertex;
import com.dreamtvs.DreamTvs;
import com.dreamtvs.dd.ManagedTag;
import com.dreamtvs.screen.ScreenKind;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Client only. The glass of one of our TVs, as the surface Dream Displays draws its picture on.
 *
 * <p>DD asks for a surface for every screen it draws, and lays every layer (video, placeholder, subtitles) out on
 * it. Its own flat surface is the whole front face of the block box; each {@link ScreenKind} says how far back our
 * glass is and how much of the face it covers, so for our screens {@code ScreenRendererMixin} swaps in this one,
 * whose edges end under the bezel.
 *
 * <p>Built on DD client internals (1.10.13). If they change, {@link #of} gives DD's surface back and the picture
 * floats in front of the panel instead. Render thread only.
 */
public final class TvSurface implements DisplaySurface {
    /**
     * The picture isn't drawn unless the camera is at least this far in front of the glass, in blocks. Closer
     * than that (or behind it) the bezel, which stands 1 pixel proud, hides the whole picture anyway, but a
     * quad seen exactly edge-on still bled through the bezel as a thin line.
     */
    private static final float MIN_VIEW_HEIGHT = 0.04F;

    private static final Map<DisplayScreen, TvSurface> SURFACES = new WeakHashMap<>();
    private static boolean broken;

    private final ClipCache clips = new ClipCache();
    private float overlayLift;

    /** What the quads below were made from. */
    private @Nullable ConformQuad face;
    private @Nullable ScreenKind kind;
    private float cropU;
    private float cropV;

    private List<ConformQuad> glass = List.of();
    private List<ConformQuad> video = List.of();
    private boolean hidden;

    private TvSurface() {}

    /**
     * The surface to draw {@code screen} on.
     *
     * @param dd the surface Dream Displays would use: returned as it is when the screen isn't one of ours
     */
    public static DisplaySurface of(DisplayScreen screen, DisplaySurface dd, Camera camera) {
        if (broken) return dd;
        try {
            ManagedTag.Bounds bounds = ManagedTag.read(screen.getCustomData().get(ManagedTag.KEY));
            // A flat screen is one quad. Anything else is wrapped around blocks, which our TVs never are.
            if (bounds == null || dd.getQuads().size() != 1) return dd;
            TvSurface surface = SURFACES.computeIfAbsent(screen, s -> new TvSurface());
            surface.update(screen, bounds.kind(), dd, camera);
            return surface;
        } catch (Throwable t) {
            broken = true;
            DreamTvs.LOGGER.warn("Dream Displays client internals changed; pictures aren't fitted to the TVs' glass", t);
            return dd;
        }
    }

    /** The quads to draw the video itself on: {@code surface}'s own, or cropped for a TV that crops. */
    public static List<ConformQuad> videoQuads(DisplaySurface surface) {
        return surface instanceof TvSurface tv ? tv.video : surface.getQuads();
    }

    private void update(DisplayScreen screen, ScreenKind newKind, DisplaySurface dd, Camera camera) {
        overlayLift = dd.getOverlayLift();
        ConformQuad newFace = dd.getQuads().get(0);
        boolean moved = newFace != face || newKind != kind;
        if (moved) {
            face = newFace;
            kind = newKind;
            glass = List.of(onGlass(0F, 0F, 1F, 1F, newFace.getV0(), newFace.getV1(), newFace.getV2(), newFace.getV3()));
        }
        float oldU = cropU;
        float oldV = cropV;
        crop(screen);
        if (moved || cropU != oldU || cropV != oldV) {
            video = cropU >= 1F && cropV >= 1F ? glass : List.of(cropped(glass.get(0)));
        }
        hidden = !inFront(screen, camera);
    }

    /**
     * A rectangle of the glass, in shares of its width and height from its bottom left corner as the viewer sees
     * it. The corners take their texture coordinates from {@code uv0} (bottom left) round to {@code uv3} (top left).
     */
    private ConformQuad onGlass(float x0, float y0, float x1, float y1,
                                ConformVertex uv0, ConformVertex uv1, ConformVertex uv2, ConformVertex uv3) {
        return new ConformQuad(corner(x0, y0, uv0.getU(), uv0.getV()), corner(x1, y0, uv1.getU(), uv1.getV()),
                corner(x1, y1, uv2.getU(), uv2.getV()), corner(x0, y1, uv3.getU(), uv3.getV()),
                face.getNx(), face.getNy(), face.getNz());
    }

    /**
     * A full-width strip of the glass with an upright texture on it: {@code v0} at its bottom edge, {@code v1} at
     * its top. Heights are shares of the glass's height, from the bottom.
     */
    ConformQuad strip(float y0, float y1, float v0, float v1) {
        return new ConformQuad(corner(0F, y0, 0F, v0), corner(1F, y0, 1F, v0), corner(1F, y1, 1F, v1),
                corner(0F, y1, 0F, v1), face.getNx(), face.getNy(), face.getNz());
    }

    /** The point of the glass at {@code x}, {@code y} (shares of its size). DD's corners go round from bottom left. */
    private ConformVertex corner(float x, float y, float u, float v) {
        ConformVertex origin = face.getV0();
        ConformVertex right = face.getV1();
        ConformVertex up = face.getV3();
        float width = distance(origin, right);
        float height = distance(origin, up);
        // Shares of the whole front face, inside the kind's margins.
        float left = kind.left() / width;
        float bottom = kind.bottom() / height;
        float fx = left + x * (1F - left - kind.right() / width);
        float fy = bottom + y * (1F - bottom - kind.top() / height);
        // Back from the face onto the glass, against the direction it faces.
        float d = kind.depth();
        return new ConformVertex(
                origin.getX() + (right.getX() - origin.getX()) * fx + (up.getX() - origin.getX()) * fy - face.getNx() * d,
                origin.getY() + (right.getY() - origin.getY()) * fx + (up.getY() - origin.getY()) * fy - face.getNy() * d,
                origin.getZ() + (right.getZ() - origin.getZ()) * fx + (up.getZ() - origin.getZ()) * fy - face.getNz() * d,
                u, v, face.getNx(), face.getNy(), face.getNz());
    }

    private static float distance(ConformVertex a, ConformVertex b) {
        float x = b.getX() - a.getX();
        float y = b.getY() - a.getY();
        float z = b.getZ() - a.getZ();
        return (float) Math.sqrt(x * x + y * y + z * z);
    }

    /**
     * Works out which part of the video texture fills the glass, as a share of its width and height around the
     * centre. DD's texture has the shape of the screen's block box, with the whole video fitted inside it between
     * black bars.
     */
    private void crop(DisplayScreen screen) {
        cropU = 1F;
        cropV = 1F;
        double videoAspect = screen.getVideoContentAspect(); // 0 before the first frame
        int textureHeight = screen.getTextureHeight();
        double textureAspect = textureHeight > 0 ? screen.getTextureWidth() / (double) textureHeight : 0.0;
        if (!kind.fillsGlass() || videoAspect <= 0 || textureAspect <= 0) return;
        double glassAspect = kind.pictureAspect(screen.getWidth(), screen.getHeight());
        // The video inside the texture, as shares of the texture's width and height.
        double videoU = videoAspect >= textureAspect ? 1.0 : videoAspect / textureAspect;
        double videoV = videoAspect >= textureAspect ? textureAspect / videoAspect : 1.0;
        // The biggest window of the glass's shape that stays inside the video: its edges are cut off, no bars.
        double u;
        double v;
        if (videoAspect >= glassAspect) {
            v = videoV;
            u = glassAspect * v / textureAspect;
        } else {
            u = videoU;
            v = u * textureAspect / glassAspect;
        }
        boolean sideways = (screen.getRotation().getQuarterTurns() & 1) == 1;
        cropU = (float) (sideways ? v : u);
        cropV = (float) (sideways ? u : v);
    }

    private ConformQuad cropped(ConformQuad quad) {
        return new ConformQuad(cropped(quad.getV0()), cropped(quad.getV1()), cropped(quad.getV2()), cropped(quad.getV3()),
                quad.getNx(), quad.getNy(), quad.getNz());
    }

    private ConformVertex cropped(ConformVertex c) {
        return new ConformVertex(c.getX(), c.getY(), c.getZ(),
                0.5F + (c.getU() - 0.5F) * cropU, 0.5F + (c.getV() - 0.5F) * cropV, c.getOx(), c.getOy(), c.getOz());
    }

    /** Whether the camera is far enough in front of the glass to see it. */
    private boolean inFront(DisplayScreen screen, Camera camera) {
        Vec3 eye = CameraCompatKt.cameraPosition(camera);
        double x = eye.x();
        double y = eye.y();
        double z = eye.z();
        // For a screen another mod has moved: the camera as seen from the screen's stored blocks.
        DisplayTransform transform = MovedDisplays.INSTANCE.screenTransform(screen, MovedDisplays.INSTANCE.partialTick());
        if (transform != null) {
            Vector3 local = transform.toLocal(x, y, z);
            x = local.getX();
            y = local.getY();
            z = local.getZ();
        }
        DisplayBox box = screen.getBox();
        ConformVertex on = glass.get(0).getV0();
        double height = (x - box.getMinX() - on.getX()) * face.getNx()
                + (y - box.getMinY() - on.getY()) * face.getNy()
                + (z - box.getMinZ() - on.getZ()) * face.getNz();
        // Without a bezel the picture shows from any angle in front, so only a view from behind is skipped.
        return height >= (kind.hasBezel() ? MIN_VIEW_HEIGHT : 0F);
    }

    ScreenKind kind() {
        return kind;
    }

    /** The glass, or nothing when it can't be seen from here: DD skips a screen without quads. */
    @Override
    public List<ConformQuad> getQuads() {
        return hidden ? List.of() : glass;
    }

    @Override
    public float getOverlayLift() {
        return overlayLift;
    }

    @Override
    public List<ConformQuad> clipped(ClipSlot slot, float u0, float v0, float u1, float v1) {
        return clips.clip(glass, slot, u0, v0, u1, v1);
    }
}
