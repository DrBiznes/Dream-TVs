package com.dreamtvs.client;

import com.dreamtvs.DreamTvs;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Client only. Optional Sable support, through Sable's companion API ({@code dev.ryanhcode.sable.companion}).
 *
 * <p>A Sable sub-level (a ship, a contraption) keeps its blocks in a "plot grid" far away from where it's drawn,
 * and a pose places them in the world. TV blocks on a sub-level, and so the bounds dreamdisplays-sable moves our
 * screens to, are in plot-grid coordinates; anything that measures them against a player has to go through the
 * pose first.
 *
 * <p>Reflection only, so there's no build dependency and nothing happens without Sable. Any failure turns the
 * support off for the session (logged once) and the remote behaves as before.
 */
final class SableCompat {
    private static final String COMPANION = "dev.ryanhcode.sable.companion.";

    /** {@code SableCompanion.INSTANCE}, or {@code null} without Sable. */
    private static @Nullable Object companion;
    /** {@code (SableCompanion, Vec3i) -> ClientSubLevelAccess}. */
    private static MethodHandle containing;
    /** {@code (SubLevelAccess) -> Pose3dc}. */
    private static MethodHandle pose;
    /** {@code (Pose3dc, Vec3) -> Vec3}, sub-level to world. */
    private static MethodHandle toWorld;
    /** {@code (Pose3dc, Vec3) -> Vec3}, world to sub-level. */
    private static MethodHandle toLocal;

    static {
        try {
            ClassLoader loader = SableCompat.class.getClassLoader();
            Class<?> companionType = Class.forName(COMPANION + "SableCompanion", true, loader);
            Class<?> clientAccess = Class.forName(COMPANION + "ClientSubLevelAccess", false, loader);
            Class<?> access = Class.forName(COMPANION + "SubLevelAccess", false, loader);
            Class<?> poseType = Class.forName(COMPANION + "math.Pose3dc", false, loader);
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            containing = lookup.findVirtual(companionType, "getContainingClient", MethodType.methodType(clientAccess, Vec3i.class));
            pose = lookup.findVirtual(access, "logicalPose", MethodType.methodType(poseType));
            toWorld = lookup.findVirtual(poseType, "transformPosition", MethodType.methodType(Vec3.class, Vec3.class));
            toLocal = lookup.findVirtual(poseType, "transformPositionInverse", MethodType.methodType(Vec3.class, Vec3.class));
            companion = companionType.getField("INSTANCE").get(null);
            DreamTvs.LOGGER.info("Sable found; the TV remote measures range on sub-levels");
        } catch (ClassNotFoundException e) {
            companion = null; // No Sable: the normal case.
        } catch (Throwable t) {
            DreamTvs.LOGGER.warn("Sable's companion API changed; the TV remote ignores sub-levels", t);
            companion = null;
        }
    }

    private SableCompat() {}

    /** Where a sub-level puts its blocks in the world: maps points between plot-grid and world coordinates. */
    record Pose(Object pose) {
        Vec3 toWorld(Vec3 local) throws Throwable {
            return (Vec3) SableCompat.toWorld.invoke(pose, local);
        }

        Vec3 toLocal(Vec3 world) throws Throwable {
            return (Vec3) SableCompat.toLocal.invoke(pose, world);
        }
    }

    /** The pose of the Sable sub-level holding the block at {@code pos}, or {@code null} if it isn't on one. */
    static @Nullable Pose poseAt(Vec3i pos) {
        Object instance = companion;
        if (instance == null) return null;
        try {
            Object subLevel = containing.invoke(instance, pos);
            if (subLevel == null) return null;
            Object p = pose.invoke(subLevel);
            return p == null ? null : new Pose(p);
        } catch (Throwable t) {
            fail(t);
            return null;
        }
    }

    /** Something went wrong calling Sable: log once and stop trying. */
    static void fail(Throwable t) {
        if (companion == null) return;
        companion = null;
        DreamTvs.LOGGER.warn("Sable call failed; the TV remote ignores sub-levels from now on", t);
    }
}
