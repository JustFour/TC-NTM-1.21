package traincraft.client.render.structure;

import com.hbm.tileentity.network.TileEntityPylonBase;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import traincraft.ntm.MastGeometry;
import traincraft.ntm.OverheadWireBlockEntity;

/**
 * Draws an overhead line mast and its half of every span. The mast is a tapered reinforced concrete pole on a
 * footing, with steel bands, an insulated tubular cantilever held up by a tie rod, a steady arm for each contact
 * wire, a number plate and an earth lead. Each mast draws its half of a span to the midpoint, as NTM's pylons do:
 * the catenary wire sagging between supports, the zig-zagging contact wire and the droppers between them. A
 * feeder to a substation is drawn the way NTM draws its own lines, so the substation's half meets it.
 */
public final class MastRenderer implements BlockEntityRenderer<OverheadWireBlockEntity> {

    private enum Material {
        CONCRETE("minecraft:textures/block/smooth_stone.png", 0xFFD2D2CA),
        FOOTING("minecraft:textures/block/polished_andesite.png", 0xFFFFFFFF),
        STEEL("minecraft:textures/block/iron_block.png", 0xFF7E8288),
        BAND("minecraft:textures/block/iron_block.png", 0xFFB4B8BC),
        INSULATOR("minecraft:textures/block/brown_terracotta.png", 0xFFFFFFFF),
        MESSENGER("minecraft:textures/block/iron_block.png", 0xFF34363A),
        CONTACT("minecraft:textures/block/copper_block.png", 0xFF8A5E40),
        DROPPER("minecraft:textures/block/iron_block.png", 0xFF55585C),
        PLATE("minecraft:textures/block/white_concrete.png", 0xFFFFFFFF),
        NUMBERS("minecraft:textures/block/black_concrete.png", 0xFFFFFFFF),
        FEEDER("hbm:textures/models/network/wire.png", 0xFFFFFFFF);

        final RenderType type;
        final int tint;

        Material(String texture, int tint) {
            this.type = RenderType.entitySolid(ResourceLocation.parse(texture));
            this.tint = tint;
        }
    }

    private static final double FOOTING_TOP = 0.18;
    private static final int POLE_SEGMENTS = 8;
    private static final int FEEDER_SEGMENTS = 10;

    public MastRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public AABB getRenderBoundingBox(OverheadWireBlockEntity mast) {
        return mast.renderBox();
    }

    @Override
    public boolean shouldRenderOffScreen(OverheadWireBlockEntity mast) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public void render(OverheadWireBlockEntity mast, float partialTicks, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        Painter paint = new Painter(poseStack.last(), buffers, light, OverlayTexture.NO_OVERLAY, mast.facing());
        drawMast(paint, mast.twoTracks(), mast.getBlockPos());
        drawSpans(paint, mast);
    }

    /** The mast alone, standing in a unit cube, for the item. */
    public static void renderItem(PoseStack poseStack, MultiBufferSource buffers, boolean twoTracks, int light, int overlay) {
        double tip = tipAcross(twoTracks);
        double height = MastGeometry.POLE_TOP + 0.1;
        double width = tip + 0.35;
        float scale = (float) (0.95 / Math.max(height, width));
        poseStack.pushPose();
        poseStack.translate(0.5, 0.02, 0.5);
        poseStack.scale(scale, scale, scale);
        // Facing south, the cantilever reaches east (+x) from x = 0.5; centre the whole.
        poseStack.translate(-(0.5 + (tip - 0.3) / 2), 0, -0.5);
        drawMast(new Painter(poseStack.last(), buffers, light, overlay, Direction.SOUTH), twoTracks, BlockPos.ZERO);
        poseStack.popPose();
    }

    // --- the mast ---

    private static double tipAcross(boolean twoTracks) {
        return MastGeometry.trackAcross(MastGeometry.tracks(twoTracks) - 1) + 0.35;
    }

    private static double poleHalf(boolean twoTracks, double y) {
        double base = twoTracks ? 0.21 : 0.18;
        return base - 0.065 * (y - FOOTING_TOP) / (MastGeometry.POLE_TOP - FOOTING_TOP);
    }

    private static final double CONSOLE_ROOT_Y = 3.6;
    private static final double CONSOLE_RISE = 0.08;
    private static final double TIE_ROOT_Y = 4.1;
    private static final double STEADY_Y = 3.0;

    private static double consoleY(double a, double rootA, double tipA) {
        return CONSOLE_ROOT_Y + CONSOLE_RISE * (a - rootA) / (tipA - rootA);
    }

    private static void drawMast(Painter p, boolean twoTracks, BlockPos pos) {
        double tip = tipAcross(twoTracks);

        // Footing and the tapered pole, octagonal in section.
        p.box(Material.FOOTING, -0.3, 0.3, 0, FOOTING_TOP, -0.3, 0.3);
        p.box(Material.FOOTING, -0.24, 0.24, FOOTING_TOP, FOOTING_TOP + 0.05, -0.24, 0.24);
        double step = (MastGeometry.POLE_TOP - FOOTING_TOP) / POLE_SEGMENTS;
        for (int i = 0; i < POLE_SEGMENTS; i++) {
            double y0 = FOOTING_TOP + i * step;
            double y1 = y0 + step;
            double h = poleHalf(twoTracks, (y0 + y1) / 2);
            p.box(Material.CONCRETE, -h, h, y0, y1, -h * 0.62, h * 0.62);
            p.box(Material.CONCRETE, -h * 0.62, h * 0.62, y0, y1, -h, h);
        }
        double top = poleHalf(twoTracks, MastGeometry.POLE_TOP);
        p.box(Material.STEEL, -top - 0.01, top + 0.01, MastGeometry.POLE_TOP, MastGeometry.POLE_TOP + 0.06, -top - 0.01, top + 0.01);

        // Steel bands where the fittings clamp on.
        for (double y : new double[] {STEADY_Y, CONSOLE_ROOT_Y, TIE_ROOT_Y}) {
            double h = poleHalf(twoTracks, y) + 0.02;
            p.box(Material.BAND, -h, h, y - 0.05, y + 0.05, -h, h);
        }

        // The cantilever: a tube from its insulator at the pole out over the tracks, held by a tie rod.
        double rootA = poleHalf(twoTracks, CONSOLE_ROOT_Y) + 0.04;
        Vec3 consoleRoot = local(rootA, CONSOLE_ROOT_Y, 0);
        Vec3 consoleTip = local(tip, CONSOLE_ROOT_Y + CONSOLE_RISE, 0);
        p.beam(Material.STEEL, consoleRoot, consoleTip, 0.075);
        p.box(Material.STEEL, tip - 0.02, tip + 0.03, CONSOLE_ROOT_Y + CONSOLE_RISE - 0.05, CONSOLE_ROOT_Y + CONSOLE_RISE + 0.05, -0.05, 0.05);
        insulator(p, consoleRoot, consoleTip, 0.07, 0.25, 5);

        double tieRootA = poleHalf(twoTracks, TIE_ROOT_Y) + 0.03;
        Vec3 tieRoot = local(tieRootA, TIE_ROOT_Y, 0);
        Vec3 tieEnd = local(tip - 0.12, consoleY(tip - 0.12, rootA, tip) + 0.04, 0);
        p.beam(Material.STEEL, tieRoot, tieEnd, 0.045);
        insulator(p, tieRoot, tieEnd, 0.06, 0.22, 4);

        int tracks = MastGeometry.tracks(twoTracks);
        double stagger = MastGeometry.stagger(pos);
        for (int track = 0; track < tracks; track++) {
            double a = MastGeometry.trackAcross(track);
            // The saddle the catenary wire rests in, on top of the tube.
            double cy = consoleY(a, rootA, tip);
            p.box(Material.STEEL, a - 0.06, a + 0.06, cy + 0.03, MastGeometry.MESSENGER_HEIGHT - 0.02, -0.035, 0.035);
            p.box(Material.STEEL, a - 0.02, a + 0.02, cy - 0.04, cy + 0.04, -0.05, 0.05);

            // The steady arm: an insulated bracket off the pole, then a light arm holding the contact wire aside.
            double bracketEnd = a - 0.45;
            Vec3 bracketRoot = local(poleHalf(twoTracks, STEADY_Y) + 0.04, STEADY_Y, 0);
            Vec3 bracketTip = local(bracketEnd, STEADY_Y + 0.06, 0);
            p.beam(Material.STEEL, bracketRoot, bracketTip, 0.05);
            if (track == 0) insulator(p, bracketRoot, bracketTip, 0.05, 0.2, 4);
            Vec3 clamp = local(a + stagger, MastGeometry.CONTACT_HEIGHT + 0.02, 0);
            p.beam(Material.STEEL, bracketTip, clamp, 0.03);
            p.box(Material.STEEL, a + stagger - 0.03, a + stagger + 0.03, MastGeometry.CONTACT_HEIGHT - 0.01, MastGeometry.CONTACT_HEIGHT + 0.05, -0.04, 0.04);
            // A short stay from the tube down to the steady arm.
            p.beam(Material.DROPPER, local(bracketEnd + 0.05, consoleY(bracketEnd + 0.05, rootA, tip) - 0.02, 0), bracketTip, 0.02);
        }

        // Number plate facing the track, and the earth lead down the back of the pole.
        double plateY = 1.75;
        double h = poleHalf(twoTracks, plateY);
        p.box(Material.PLATE, h, h + 0.015, plateY - 0.13, plateY + 0.13, -0.1, 0.1);
        p.box(Material.NUMBERS, h + 0.015, h + 0.02, plateY - 0.05, plateY + 0.06, -0.06, 0.06);
        double back = -poleHalf(twoTracks, 0.5) - 0.012;
        p.beam(Material.DROPPER, local(back, FOOTING_TOP + 0.05, 0.03), local(-poleHalf(twoTracks, CONSOLE_ROOT_Y) - 0.012, CONSOLE_ROOT_Y, 0.03), 0.02);
    }

    /** Glass-disc insulators threaded on a rod near its root: {@code count} discs over {@code length} blocks. */
    private static void insulator(Painter p, Vec3 root, Vec3 end, double start, double length, int count) {
        Vec3 dir = end.subtract(root).normalize();
        for (int i = 0; i < count; i++) {
            Vec3 centre = root.add(dir.scale(start + length * (i + 0.5) / count));
            p.beam(Material.INSULATOR, centre.subtract(dir.scale(0.014)), centre.add(dir.scale(0.014)), 0.12);
        }
    }

    // --- the spans ---

    private static void drawSpans(Painter p, OverheadWireBlockEntity mast) {
        Level level = mast.getLevel();
        if (level == null) return;
        BlockPos at = mast.getBlockPos();
        for (BlockPos peerPos : mast.getConnected()) {
            BlockEntity peer = level.getBlockEntity(peerPos);
            Vec3 offset = Vec3.atLowerCornerOf(peerPos.subtract(at));
            if (peer instanceof OverheadWireBlockEntity other) {
                catenary(p, mast, other, offset);
            } else if (peer instanceof TileEntityPylonBase pylon) {
                feeder(p, mast, pylon, offset);
            }
        }
    }

    private static void catenary(Painter p, OverheadWireBlockEntity mast, OverheadWireBlockEntity peer, Vec3 offset) {
        int tracks = Math.min(MastGeometry.tracks(mast.twoTracks()), MastGeometry.tracks(peer.twoTracks()));
        boolean ownsMiddle = mast.getBlockPos().asLong() < peer.getBlockPos().asLong();
        for (int track = 0; track < tracks; track++) {
            Vec3 ms = MastGeometry.messenger(mast.facing(), track);
            Vec3 mp = MastGeometry.messenger(peer.facing(), track).add(offset);
            Vec3 cs = MastGeometry.contact(mast.facing(), mast.getBlockPos(), track);
            Vec3 cp = MastGeometry.contact(peer.facing(), peer.getBlockPos(), track).add(offset);
            double length = ms.distanceTo(mp);
            double sag = Math.min(0.32, length * 0.04);

            Vec3 previous = ms;
            int segments = 8;
            for (int i = 1; i <= segments; i++) {
                double t = 0.5 * i / segments;
                Vec3 next = sagged(ms, mp, t, sag);
                p.rod(Material.MESSENGER, previous, next, 0.035);
                previous = next;
            }
            p.rod(Material.CONTACT, cs, cs.lerp(cp, 0.5), 0.045);

            int droppers = Math.max(2, (int) Math.round(length / 1.1));
            for (int k = 1; k < droppers; k++) {
                double t = (double) k / droppers;
                if (t > 0.5 + 1e-6 || (Math.abs(t - 0.5) < 1e-6 && !ownsMiddle)) continue;
                Vec3 upper = sagged(ms, mp, t, sag);
                Vec3 lower = cs.lerp(cp, t).add(0, 0.02, 0);
                if (upper.y - lower.y > 0.06) p.rod(Material.DROPPER, upper, lower, 0.018);
            }
        }
    }

    private static Vec3 sagged(Vec3 from, Vec3 to, double t, double sag) {
        return from.lerp(to, t).subtract(0, 4 * sag * t * (1 - t), 0);
    }

    /** Our half of the feeder, hanging the way NTM hangs the substation's half, so the two meet. */
    private static void feeder(Painter p, OverheadWireBlockEntity mast, TileEntityPylonBase pylon, Vec3 offset) {
        Vec3 from = MastGeometry.feeder(mast.facing());
        for (Vec3 mount : pylon.getMountPos()) {
            Vec3 middle = from.lerp(mount.add(offset), 0.5);
            double hang = Math.min(from.distanceTo(middle) / 15.0, 2.5);
            Vec3 previous = from;
            for (int j = 1; j <= FEEDER_SEGMENTS; j++) {
                double f = (double) j / FEEDER_SEGMENTS;
                Vec3 next = from.lerp(middle, f).subtract(0, Math.sin(f * Math.PI * 0.5) * hang, 0);
                p.rod(Material.FEEDER, previous, next, 0.0625);
                previous = next;
            }
        }
    }

    // --- drawing ---

    /** A local (across, up, along) point; the painter turns it to the mast's facing. */
    private static Vec3 local(double a, double y, double l) {
        return new Vec3(a, y, l);
    }

    private static final class Painter {
        private final PoseStack.Pose pose;
        private final MultiBufferSource buffers;
        private final int light;
        private final int overlay;
        private final Direction facing;

        Painter(PoseStack.Pose pose, MultiBufferSource buffers, int light, int overlay, Direction facing) {
            this.pose = pose;
            this.buffers = buffers;
            this.light = light;
            this.overlay = overlay;
            this.facing = facing;
        }

        /** A point of the mast's frame, relative to the block's corner. */
        private Vec3 place(Vec3 local) {
            return MastGeometry.point(facing, local.x, local.y, local.z);
        }

        void box(Material m, double a0, double a1, double y0, double y1, double l0, double l1) {
            Vec3[] c = new Vec3[8];
            for (int i = 0; i < 8; i++) {
                c[i] = place(new Vec3((i & 1) == 0 ? a0 : a1, (i & 2) == 0 ? y0 : y1, (i & 4) == 0 ? l0 : l1));
            }
            cuboid(m, c);
        }

        /** A square rod of width {@code w} between two points of the mast's own frame. */
        void beam(Material m, Vec3 from, Vec3 to, double w) {
            rod(m, place(from), place(to), w);
        }

        /** A square rod between two block-relative points. */

        void rod(Material m, Vec3 from, Vec3 to, double w) {
            Vec3 d = to.subtract(from);
            double length = d.length();
            if (length < 1e-4) return;
            Vec3 dir = d.scale(1 / length);
            Vec3 ref = Math.abs(dir.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
            Vec3 u = dir.cross(ref).normalize().scale(w / 2);
            Vec3 v = dir.cross(u).normalize().scale(w / 2);
            Vec3[] c = new Vec3[8];
            for (int i = 0; i < 8; i++) {
                Vec3 base = (i & 4) == 0 ? from : to;
                c[i] = base.add(u.scale((i & 1) == 0 ? -1 : 1)).add(v.scale((i & 2) == 0 ? -1 : 1));
            }
            cuboid(m, c);
        }

        /** Corners indexed by bits (1: first axis, 2: second, 4: third). */
        private void cuboid(Material m, Vec3[] c) {
            Vec3 centre = Vec3.ZERO;
            for (Vec3 v : c) centre = centre.add(v);
            centre = centre.scale(1 / 8.0);
            VertexConsumer buffer = buffers.getBuffer(m.type);
            int[][] faces = {{0, 2, 6, 4}, {1, 5, 7, 3}, {0, 4, 5, 1}, {2, 3, 7, 6}, {0, 1, 3, 2}, {4, 6, 7, 5}};
            for (int[] f : faces) {
                quad(buffer, m, centre, c[f[0]], c[f[1]], c[f[2]], c[f[3]]);
            }
        }

        private void quad(VertexConsumer buffer, Material m, Vec3 centre, Vec3 a, Vec3 b, Vec3 c, Vec3 d) {
            Vec3 normal = b.subtract(a).cross(d.subtract(a));
            if (normal.lengthSqr() < 1e-12) normal = c.subtract(a).cross(d.subtract(b));
            Vec3 faceCentre = a.add(b).add(c).add(d).scale(0.25);
            if (normal.dot(faceCentre.subtract(centre)) < 0) {
                Vec3 t = b;
                b = d;
                d = t;
                normal = normal.scale(-1);
            }
            normal = normal.normalize();
            float u = (float) Math.min(1.0, a.distanceTo(b));
            float v = (float) Math.min(1.0, a.distanceTo(d));
            vertex(buffer, m, a, 0, 0, normal);
            vertex(buffer, m, b, u, 0, normal);
            vertex(buffer, m, c, u, v, normal);
            vertex(buffer, m, d, 0, v, normal);
        }

        private void vertex(VertexConsumer buffer, Material m, Vec3 p, float u, float v, Vec3 n) {
            buffer.addVertex(pose, (float) p.x, (float) p.y, (float) p.z)
                    .setColor(m.tint)
                    .setUv(u, v)
                    .setOverlay(overlay)
                    .setLight(light)
                    .setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
        }
    }
}
