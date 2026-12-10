package traincraft.ntm;

import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.tank.FluidTankNTM;

/**
 * Rolling stock with an NTM tank the loading station can serve: tank cars, tenders, steam locomotives (water) and
 * diesel locomotives (fuel).
 */
public interface FluidCar {

    FluidTankNTM ntmTank();

    /** Whether {@code type} may go into the tank now. */
    boolean allows(FluidType type);

    /** Fills with up to {@code amount} of {@code type}, within the car's rules; returns what went in. */
    default int fill(FluidType type, int amount) {
        if (amount <= 0 || !allows(type)) {
            return 0;
        }
        return ntmTank().fill(type, amount, true);
    }

    /** Takes up to {@code amount} out; returns what came out. */
    default int drain(int amount) {
        FluidTankNTM tank = ntmTank();
        int drained = Math.min(Math.max(amount, 0), tank.getFill());
        if (drained > 0) {
            tank.setFill(tank.getFill() - drained);
        }
        return drained;
    }
}
