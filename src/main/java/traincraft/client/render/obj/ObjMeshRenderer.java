package traincraft.client.render.obj;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

/** Writes an immutable OBJ mesh into a NEW_ENTITY vertex buffer. */
public final class ObjMeshRenderer {
    private ObjMeshRenderer() {}

    public static void render(
            ObjMesh mesh, PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay, int colour) {
        int slots = mesh.vertexSlotCount();
        for (int i = 0; i < slots; i++) {
            buffer.addVertex(pose, mesh.posX(i), mesh.posY(i), mesh.posZ(i))
                    .setColor(colour)
                    .setUv(mesh.u(i), mesh.v(i))
                    .setOverlay(overlay)
                    .setLight(light)
                    .setNormal(pose, mesh.normX(i), mesh.normY(i), mesh.normZ(i));
        }
    }
}
