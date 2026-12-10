package traincraft.ntm;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Where the parts of an overhead line mast are, in blocks, relative to the mast block's corner. The mast is a
 * Russian-railways style reinforced concrete pole with an insulated tubular cantilever: the cantilever reaches
 * across the track to the player's left of the way they faced when placing it (Traincraft's old convention),
 * and the line runs along the direction they faced.
 *
 * <p>Local coordinates: {@code a} across the track (towards the cantilever), {@code y} up from the block's
 * bottom, {@code l} along the track.
 */
public final class MastGeometry {

    public static final double POLE_TOP = 4.25;
    /** Height of the contact wire at the support, where a pantograph meets it. */
    public static final double CONTACT_HEIGHT = 3.05;
    /** Height of the catenary (messenger) wire at the support. */
    public static final double MESSENGER_HEIGHT = 3.75;
    /** How far across the first track's wire hangs: the mast stands with one free block between it and the rails (stock is wide enough to need it), so the wire is over the track's centre two blocks out. A double mast carries a second one a track further. */
    public static final double FIRST_TRACK = 2.0;
    public static final double TRACK_SPACING = 2.0;
    /** The contact wire zig-zags this far either side of the track's centre, mast by mast. */
    public static final double STAGGER = 0.12;
    /** The feeder from a substation lands on top of the pole, on the side away from the track. */
    public static final double FEEDER_HEIGHT = 4.2;
    public static final double FEEDER_ACROSS = -0.16;

    private MastGeometry() {}

    public static Direction across(Direction facing) {
        return facing.getCounterClockWise();
    }

    /** A point in the mast's frame, relative to the block's corner. */
    public static Vec3 point(Direction facing, double a, double y, double l) {
        Direction across = across(facing);
        return new Vec3(0.5 + a * across.getStepX() + l * facing.getStepX(), y,
                0.5 + a * across.getStepZ() + l * facing.getStepZ());
    }

    public static int tracks(boolean twoTracks) {
        return twoTracks ? 2 : 1;
    }

    public static double trackAcross(int track) {
        return FIRST_TRACK + track * TRACK_SPACING;
    }

    /** Masts alternate the stagger so the contact wire sweeps the pantograph's width. */
    public static double stagger(BlockPos pos) {
        return ((pos.getX() + pos.getZ()) & 1) == 0 ? STAGGER : -STAGGER;
    }

    public static Vec3 contact(Direction facing, BlockPos pos, int track) {
        return point(facing, trackAcross(track) + stagger(pos), CONTACT_HEIGHT, 0);
    }

    public static Vec3 messenger(Direction facing, int track) {
        return point(facing, trackAcross(track), MESSENGER_HEIGHT, 0);
    }

    public static Vec3 feeder(Direction facing) {
        return point(facing, FEEDER_ACROSS, FEEDER_HEIGHT, 0);
    }
}
