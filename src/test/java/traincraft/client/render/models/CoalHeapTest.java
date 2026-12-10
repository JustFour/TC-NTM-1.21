package traincraft.client.render.models;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;

import org.junit.jupiter.api.Test;

import traincraft.TestPaths;

class CoalHeapTest {

    @Test
    void theErTendersCoalSinksAsTheFuelSlotsEmpty() throws IOException {
        VehicleModel model;
        try (var reader = Files.newBufferedReader(TestPaths.mainResource("assets/tc/vehicle_models/tender_er_ussr.json"))) {
            model = VehicleModel.read(reader);
        }
        VehicleModel.Part coal = model.parts().stream().filter(p -> p.name().equals("coal")).findFirst().orElseThrow();
        assertNull(coal.cargoPose(0), "an empty tender shows no coal");
        float low = assertNotNull(coal.cargoPose(1)).m31();
        float full = coal.cargoPose(15).m31();
        assertEquals(0.0F, full, 1e-3F, "a full tender shows the heap where it was modelled");
        assertTrue(low < -0.25F, "one slot of fuel leaves the heap well down: " + low);
        assertEquals(full, coal.cargoPose(40).m31(), 0.0F, "more than the fuel slots changes nothing");
    }

    @Test
    void theRendererGivesTheMainModelTheLoad() throws IOException {
        // the coal is part of the main model, so the renderer must pass it the filled slot count
        String renderer = Files.readString(TestPaths.projectDir().resolve("src/main/java/traincraft/client/render/RollingStockRenderer.java"));
        assertTrue(renderer.contains("state.wheelAngle, state.cargo, state.pantograph, state.lamps"));
    }

    private static <T> T assertNotNull(T value) {
        org.junit.jupiter.api.Assertions.assertNotNull(value);
        return value;
    }
}
