package traincraft.ntm;

import java.util.HashSet;
import java.util.Set;

import com.hbm.api.energymk2.CableData;
import com.hbm.api.energymk2.IEnergyReceiverMK2;
import com.hbm.api.energymk2.PowerGraph;
import com.hbm.capability.MachineCaps;
import com.hbm.tileentity.network.TileEntityPylonBase;
import com.hbm.uninos.graph.EdgeFaces;
import com.hbm.uninos.graph.EndpointRegistry;
import com.hbm.uninos.graph.GraphNode;
import com.hbm.uninos.graph.LevelNodeGraph;

import dev.golem.core.data.DataIn;
import dev.golem.core.data.DataOut;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import traincraft.structure.StructureBlock;
import traincraft.structure.StructureRegistry;

/**
 * An overhead line mast: an NTM pylon. It joins the power grid only through wires strung with NTM's wiring coil,
 * to other masts up to {@link #SPAN} blocks away or to an NTM substation, never through a cable or machine set
 * against it. Each mast keeps a small buffer of its own that the grid keeps full, and an electric locomotive
 * passing under its wire draws from that buffer through its pantograph.
 */
public class OverheadWireBlockEntity extends TileEntityPylonBase implements IEnergyReceiverMK2 {

    /** What one mast holds for a passing locomotive, in HE. */
    public static final long BUFFER = 20_000L;
    /** The longest span between two masts, or a mast and a substation, in blocks. */
    public static final double SPAN = 12.0;

    private long power;

    public OverheadWireBlockEntity(BlockPos pos, BlockState state) {
        super(StructureRegistry.OVERHEAD_WIRE_TYPE.get(), pos, state);
    }

    public Direction facing() {
        BlockState state = getBlockState();
        return state.hasProperty(StructureBlock.FACING) ? state.getValue(StructureBlock.FACING) : Direction.SOUTH;
    }

    /** Whether this mast carries the wires of two tracks. */
    public boolean twoTracks() {
        return getBlockState().is(StructureRegistry.OVERHEAD_WIRE_DOUBLE.get());
    }

    // --- NTM pylon ---

    /** The substation's kind, so its feeder can be strung to a mast. */
    @Override
    public ConnectionType getConnectionType() {
        return ConnectionType.QUAD;
    }

    /** The feeder's four conductors all land on top of the pole. */
    @Override
    public Vec3[] getMountPos() {
        Vec3 feeder = MastGeometry.feeder(facing());
        return new Vec3[] {feeder, feeder, feeder, feeder};
    }

    /** Spans are measured between pole tops. */
    @Override
    public Vec3 getConnectionPoint() {
        return Vec3.atBottomCenterOf(getBlockPos()).add(0, MastGeometry.POLE_TOP, 0);
    }

    /** A hair over the span, so a run of masts exactly {@link #SPAN} apart, or a substation that far, still reaches. */
    @Override
    public double getMaxWireLength() {
        return SPAN + 0.75;
    }

    /** Nothing plugs into the pole's sides. */
    @Override
    public boolean canConnect(com.hbm.lib.ForgeDirection dir) {
        return false;
    }

    /** No open faces: a cable laid against the pole does not feed it. */
    @Override
    protected int getCellMask(int index) {
        return 0;
    }

    @Override
    protected void syncCells() {
        super.syncCells();
        if (!(level instanceof ServerLevel server)) return;
        LevelNodeGraph<CableData> graph = PowerGraph.get(server);
        long cell = worldPosition.asLong();
        pruneLinks(graph, cell);
        // The buffer is filled through the cell itself, never through a face.
        EndpointRegistry.of(server).declare(worldPosition, worldPosition, 1 << EdgeFaces.SELF, MachineCaps.POWER_IN);
        graph.setSelfEndpoint(cell, true);
    }

    /** Drops graph links no wire stands for, such as those an earlier build made between nearby masts on its own. */
    private void pruneLinks(LevelNodeGraph<CableData> graph, long cell) {
        GraphNode<CableData> node = graph.getNode(cell);
        if (node == null || node.remoteLinks == null) return;
        Set<Long> wired = new HashSet<>();
        for (BlockPos peer : connected) wired.add(peer.asLong());
        for (long linked : node.remoteLinks.toLongArray()) {
            if (!wired.contains(linked)) graph.removeRemoteLink(cell, linked);
        }
    }

    /** Set when the chunk goes away rather than the mast: the endpoint stays declared then. */
    private boolean chunkUnloading;

    @Override
    public void onChunkUnloaded() {
        chunkUnloading = true;
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (chunkUnloading || !(level instanceof ServerLevel server)) return;
        // Never load a chunk from here: during unload and server stop that blocks the server
        // thread on a chunk that is being taken down, and the server never finishes stopping.
        var chunk = server.getChunkSource().getChunkNow(worldPosition.getX() >> 4, worldPosition.getZ() >> 4);
        if (chunk != null && !chunk.getBlockState(worldPosition).is(getBlockState().getBlock())) {
            EndpointRegistry.of(server).withdraw(worldPosition);
        }
    }

    /** The wires reach to the masts it is strung to; the renderer needs all of that in view. */
    public AABB renderBox() {
        return new AABB(worldPosition).inflate(SPAN + 1, 2, SPAN + 1).expandTowards(0, MastGeometry.POLE_TOP, 0);
    }

    // --- buffer ---

    /** Takes up to {@code amount} HE out of the buffer for a locomotive; returns what it got. */
    public long draw(long amount) {
        long taken = Math.min(Math.max(amount, 0), power);
        if (taken > 0) {
            power -= taken;
            setChanged();
        }
        return taken;
    }

    @Override
    public long getPower() {
        return power;
    }

    @Override
    public void setPower(long power) {
        this.power = Math.clamp(power, 0, BUFFER);
        setChanged();
    }

    @Override
    public long getMaxPower() {
        return BUFFER;
    }

    @Override
    public long getReceiverSpeed() {
        return BUFFER;
    }

    @Override
    protected void saveData(DataOut output) {
        super.saveData(output);
        output.putLong("power", power);
    }

    @Override
    protected void loadData(DataIn input) {
        super.loadData(input);
        power = Math.clamp(input.getLongOr("power", 0L), 0, BUFFER);
    }
}
