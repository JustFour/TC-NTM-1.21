package traincraft.bootstrap;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class StockOrderTest {

    @Test
    void eachLocomotiveLeadsTheStockBuiltForIt() {
        List<String> names = List.of(
                "passenger_class390_coach",
                "freight_heavyweight",
                "loco_steam_heavy",
                "tender_heavy",
                "loco_electric_class390_front",
                "passenger_class390_panto",
                "tank_b_unit_emdf7",
                "loco_diesel_emdf7",
                "loco_steam_gs4",
                "passenger_gs4_observatory",
                "tender_gs4",
                "passenger_cart_blue");
        assertEquals(
                List.of(
                        "loco_steam_heavy", "tender_heavy",
                        "loco_steam_gs4", "tender_gs4", "passenger_gs4_observatory",
                        "loco_diesel_emdf7", "tank_b_unit_emdf7",
                        "loco_electric_class390_front", "passenger_class390_coach", "passenger_class390_panto",
                        // a heavyweight car is not the Heavy's: the name only starts the same
                        "passenger_cart_blue", "freight_heavyweight"),
                StockOrder.order(names));
    }

    @Test
    void unitsAndEndsOfOneSetStayTogether() {
        List<String> names = List.of(
                "loco_diesel_emde8a", "loco_diesel_gp9", "loco_diesel_emde8b",
                "loco_steam_garratt_front", "loco_steam_c62", "loco_steam_garratt_rear");
        assertEquals(
                List.of("loco_steam_garratt_front", "loco_steam_garratt_rear", "loco_steam_c62",
                        "loco_diesel_emde8a", "loco_diesel_emde8b", "loco_diesel_gp9"),
                StockOrder.order(names));
    }
}
