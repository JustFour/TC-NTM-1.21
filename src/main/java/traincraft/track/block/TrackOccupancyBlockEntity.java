package traincraft.track.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import org.jspecify.annotations.Nullable;

import traincraft.bootstrap.BlockEntityRegistry;

public class TrackOccupancyBlockEntity extends BlockEntity {

    /** Position of the {@link TrackBlockEntity} this gag belongs to. */
    private int originX;

    private int originY;
    private int originZ;

    /**
     * Collision height, in blocks. Only the slope family varies it: a ramp's gags step upwards, so
     * each one needs its own height for pedestrians to walk up the slope.
     */
    private double bbHeight = 0.125;

    private @Nullable String type;

    public TrackOccupancyBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityRegistry.TC_RAIL_GAG.get(), pos, state);
    }

    public void setOrigin(int x, int y, int z) {
        this.originX = x;
        this.originY = y;
        this.originZ = z;
    }

    public double collisionHeight() {
        return bbHeight;
    }

    public void setCollisionHeight(double height) {
        if (!Double.isFinite(height) || height < 0)
            throw new IllegalArgumentException("Invalid collision height");
        bbHeight = height;
        setChanged();
    }

    public BlockPos origin() {
        return new BlockPos(originX, originY, originZ);
    }

    public @Nullable String getTypeLabel() {
        return type;
    }

    public void setTypeLabel(@Nullable String type) {
        this.type = type;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public void handleUpdateTag(CompoundTag input, HolderLookup.Provider registries) {
        loadWithComponents(input, registries);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        handleUpdateTag(packet.getTag(), registries);
    }

    @Override
    protected void saveAdditional(CompoundTag output, HolderLookup.Provider registries) {
        super.saveAdditional(output, registries);
        output.putInt("originX", originX);
        output.putInt("originY", originY);
        output.putInt("originZ", originZ);
        output.putDouble("bbHeight", bbHeight);
        if (type != null) {
            output.putString("type", type);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag input, HolderLookup.Provider registries) {
        super.loadAdditional(input, registries);
        originX = input.getInt("originX");
        originY = input.getInt("originY");
        originZ = input.getInt("originZ");
        bbHeight = input.contains("bbHeight", Tag.TAG_ANY_NUMERIC) ? input.getDouble("bbHeight") : 0.125;
        type = input.contains("type", Tag.TAG_STRING) ? input.getString("type") : null;
    }
}
