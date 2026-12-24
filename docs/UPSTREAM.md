# Upstream requests for Dream Displays

Drafts for issues or PRs on [arnodoelinger/dreamdisplays](https://github.com/arnodoelinger/dreamdisplays). Nothing
here has been filed yet. Each one would let Dream TVs drop a workaround that relies on DD internals.

Checked against Dream Displays **1.10.13**.

Done upstream in 1.10.11 and now used: `DisplayVeto.Cleanup` (keep addon displays through the join-time
base-material cleanup) and `ServerDisplay.box` (a display's blocks and facing).

---

## 1. Opt out of block protection for addon-managed displays

**Problem.** `VanillaProtectionListener.handleBreak` cancels every block break inside a display box. Addons whose
blocks *are* the display need those blocks to stay breakable, with their own permission rules.

**Dream TVs workaround.** A break hook that runs before DD's (Fabric: an earlier `PlayerBlockBreakEvents.BEFORE`
phase; NeoForge: `BlockEvent.BreakEvent` at `HIGHEST`) and shrinks the display out of the way first.

**Ask:** a per-display protection setting (e.g. `ServerDisplay.protection = NONE | BREAK_ONLY | FULL`), or a
`DisplayVeto.Protect(display, pos, actor)` hook that addons can allow.

## 2. Publish `dreamdisplays-api` to a Maven repository

**Problem.** Only the full mod jars are published (GitHub, Modrinth, CurseForge). Addons compile against the
Modrinth Maven mod jar, which works but pulls in every internal class.

**Ask:** publish the `dreamdisplays-api` artifact (Maven Central, or a GitHub Packages / Modrinth Maven entry).

## 3. A per-display option for how the video fits the screen (fill / crop)

**Problem.** The client always fits the whole video inside the display's block box and pads the rest with black
bars. The video texture has the shape of the box (square for a 1×1 display), so a 16:9 video on a 1×1 display is
letterboxed inside a square. An addon whose visible screen isn't the shape of the box can't change that. Our CRT TV
is one block with a 4:3 tube: stretching the square picture onto the tube makes the video about 1.4 times too
wide, with bars on top of that.

**Dream TVs workaround.** `PictureLayerMixin` replaces the quads `PictureLayer.draw` asks the surface for, with ones
whose texture coordinates cover only the centre of the texture. The crop window is worked out from
`DisplayScreen.videoContentAspect` and the texture size, and it assumes the video is centred in the texture.

**Ask (any one of these):**
- A per-display fit mode, e.g. `ServerDisplay.fit = CONTAIN | COVER | STRETCH` (`CONTAIN` being today's behaviour),
  synced to clients like the other display settings. `COVER` fills the display and cuts off the overflow.
- Or a per-display content aspect, e.g. `ServerDisplay.contentAspect = 4.0 / 3.0`, meaning "the visible screen has
  this shape, fit the video to that instead of to the block box". With `COVER` this is exactly what the CRT needs.
- Or, most general, a per-display source rectangle in texture coordinates (`u0, v0, u1, v1`) that the client
  applies when it draws the video quad.

Any of these would let us delete `PictureLayerMixin`.

## 4. With Photon, displays are drawn over the player's hand

**Problem.** With the Photon shader pack (v1.4, Iris), a display behind the player's hand or held item is drawn in
front of it. It happens with DD's own picture, with or without `unshaded-displays`, so it comes from the draw inside
the level pass. Complementary Reimagined (r5.10.1) is fine. Seen on 1.21.1 and 1.21.11; 26.3 and 26.4
are fine. DD 1.10.11 did it too.

**Dream TVs workaround.** None.

**Ask:** keep displays behind the hand under Photon.
