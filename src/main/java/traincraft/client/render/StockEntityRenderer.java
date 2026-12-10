package traincraft.client.render;

import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.phys.AABB;

import traincraft.vehicle.entity.RollingStockEntity;

/** Common culling for stock whose model extends well beyond its collision box. */
abstract class StockEntityRenderer<T extends RollingStockEntity> extends EntityRenderer<T> {
    StockEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    @Override
    public boolean shouldRender(T entity, Frustum frustum, double x, double y, double z) {
        if (super.shouldRender(entity, frustum, x, y, z)) {
            return true;
        }
        if (!entity.shouldRender(x, y, z)) {
            return false;
        }
        AABB bounds = entity.getBoundingBox().inflate(6.5, 0.5, 6.5).expandTowards(0.0, 3.0, 0.0);
        return !bounds.hasNaN() && frustum.isVisible(bounds);
    }
}
