package traincraft.client.render.models;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CrankTest {

    private static final float LENGTH = -19.5F;

    private static VehicleModel.Crank crank(VehicleModel.CrankRole role) {
        return new VehicleModel.Crank(role, -14.0F, 4.4F, 1.8F, (float) Math.toRadians(90), LENGTH, 8.5F);
    }

    @Test
    void theMainRodStillReachesTheCrossheadAsTheWheelsTurn() {
        VehicleModel.Crank main = crank(VehicleModel.CrankRole.MAIN);
        VehicleModel.Crank slide = crank(VehicleModel.CrankRole.SLIDE);
        // where the rod's far end was modelled, relative to its pin
        float startX = main.crossX(0.0F) - main.pinX(0.0F), startY = 8.5F - main.pinY(0.0F);
        for (float wheel = 0.0F; wheel < 6.3F; wheel += 0.4F) {
            float turn = main.turn(wheel);
            float endX = main.pinX(wheel) + startX * (float) Math.cos(turn) - startY * (float) Math.sin(turn);
            float endY = main.pinY(wheel) + startX * (float) Math.sin(turn) + startY * (float) Math.cos(turn);
            assertEquals(slide.crossX(0.0F) + slide.shiftX(wheel), endX, 1e-3, "rod end on the crosshead at " + wheel);
            assertEquals(8.5F, endY, 1e-3, "crosshead stays in its guides at " + wheel);
        }
    }

    @Test
    void theCouplingRodFollowsThePinWithoutTurning() {
        VehicleModel.Crank rod = crank(VehicleModel.CrankRole.ROD);
        float quarter = (float) (Math.PI / 2);
        // a quarter turn on from the top: the pin goes from above the axle to behind it
        assertEquals(-1.8F, rod.shiftX(quarter), 1e-4);
        assertEquals(-1.8F, rod.shiftY(quarter), 1e-4);
        assertEquals(0.0F, rod.turn(quarter), 0.0F);
    }
}
