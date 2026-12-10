package traincraft.development.gametest;

import java.util.Map;
import java.util.function.Consumer;

import com.hbm.blocks.bomb.ModBombBlocks;
import com.hbm.config.BombConfig;
import com.hbm.entity.logic.EntityNukeExplosionMK5;
import com.hbm.items.ModBombItems;
import com.hbm.items.ModMissileItems;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;

import traincraft.bootstrap.EntityRegistry;
import traincraft.vehicle.entity.NukeFlatFreightEntity;
import traincraft.vehicle.inventory.NukeFlatMenu;

/** The special flat and its Gadget: which parts fit where, arming, aborting, the detonator, and the blast. */
final class NukeFlatGameTests {

    static void register(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("gadget_parts_fit_only_their_slots", NukeFlatGameTests::partsFit);
        tests.put("a_complete_gadget_arms_and_aborts", NukeFlatGameTests::armsAndAborts);
        tests.put("an_incomplete_gadget_refuses_to_arm", NukeFlatGameTests::refusesIncomplete);
        tests.put("a_detonator_binds_to_the_special_flat", NukeFlatGameTests::detonatorBinds);
        tests.put("the_gadget_countdown_goes_off", NukeFlatGameTests::countdownGoesOff);
    }

    private static NukeFlatFreightEntity wagon(GameTestHelper h) {
        NukeFlatFreightEntity wagon = EntityRegistry.FREIGHT_NUKE_FLAT.get().create(h.getLevel());
        var p = h.absolutePos(new BlockPos(1, 3, 1));
        wagon.setPos(p.getX() + .5, p.getY(), p.getZ() + .5);
        return wagon;
    }

    /** The stack each slot takes, as the Gadget block has them. */
    private static ItemStack part(int slot) {
        if (slot == NukeFlatFreightEntity.GADGET) return new ItemStack(ModBombBlocks.nuke_gadget.get().asItem());
        if (slot == NukeFlatFreightEntity.WIRING) return new ItemStack(ModBombItems.gadget_wireing.get());
        if (slot == NukeFlatFreightEntity.CORE) return new ItemStack(ModBombItems.gadget_core.get());
        return new ItemStack(ModBombItems.early_explosive_lenses.get());
    }

    /** Loads the bomb through the menu's slots, the way a player does: the Gadget first, then its parts. */
    private static void load(NukeFlatMenu menu) {
        for (int slot = 0; slot < NukeFlatFreightEntity.SLOTS; slot++) {
            menu.slots.get(slot).set(part(slot));
        }
    }

    private static void partsFit(GameTestHelper h) {
        NukeFlatFreightEntity wagon = wagon(h);
        h.assertTrue(wagon.canPlaceItem(NukeFlatFreightEntity.GADGET, part(NukeFlatFreightEntity.GADGET)),
                "The Gadget goes in its own slot");
        h.assertFalse(wagon.canPlaceItem(0, part(NukeFlatFreightEntity.WIRING)),
                "A part does not go in the Gadget's slot");
        h.assertFalse(wagon.canPlaceItem(0, new ItemStack(Items.DIRT)), "Nothing else goes in at all");

        // the parts wait for the Gadget itself
        for (int slot = NukeFlatFreightEntity.WIRING; slot < NukeFlatFreightEntity.SLOTS; slot++) {
            h.assertFalse(wagon.canPlaceItem(slot, part(slot)),
                    "Slot " + slot + " takes nothing before the Gadget is installed");
        }
        wagon.setItem(NukeFlatFreightEntity.GADGET, part(NukeFlatFreightEntity.GADGET));
        wagon.setChanged();
        h.assertTrue(wagon.gadgetInstalled(), "The Gadget is on the cradle");
        h.assertTrue(wagon.canPlaceItem(NukeFlatFreightEntity.WIRING, part(NukeFlatFreightEntity.WIRING)),
                "The wiring goes in the wiring slot");
        h.assertTrue(wagon.canPlaceItem(NukeFlatFreightEntity.CORE, part(NukeFlatFreightEntity.CORE)),
                "The core goes in the core slot");
        for (int slot = 2; slot < NukeFlatFreightEntity.CORE; slot++) {
            h.assertTrue(wagon.canPlaceItem(slot, part(slot)), "A lens goes in a lens slot: " + slot);
        }
        h.assertFalse(wagon.canPlaceItem(2, part(NukeFlatFreightEntity.CORE)),
                "The core does not go in a lens slot");
        h.assertFalse(wagon.canPlaceItem(NukeFlatFreightEntity.WIRING, part(2)),
                "A lens does not go in the wiring slot");
        h.succeed();
    }

    private static void armsAndAborts(GameTestHelper h) {
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        NukeFlatFreightEntity wagon = wagon(h);
        NukeFlatMenu menu = new NukeFlatMenu(0, player.getInventory(), wagon);

        h.assertFalse(wagon.isComplete(), "An empty flat holds no bomb");
        load(menu);
        h.assertTrue((wagon.parts() & NukeFlatFreightEntity.HAS_WIRING) != 0, "The wiring is in");
        h.assertTrue((wagon.parts() & NukeFlatFreightEntity.HAS_BODY) != 0, "The lenses and the core are in");
        h.assertTrue(wagon.isComplete(), "The bomb is assembled");
        h.assertTrue(wagon.timerSeconds() == 10, "The timer starts at ten seconds, was " + wagon.timerSeconds());

        h.assertTrue(wagon.pressButton(player, NukeFlatFreightEntity.BUTTON_PLUS_10), "The timer takes +10");
        h.assertTrue(wagon.timerSeconds() == 20, "The timer is twenty seconds, was " + wagon.timerSeconds());

        h.assertTrue(wagon.pressButton(player, NukeFlatFreightEntity.BUTTON_START), "A complete bomb arms");
        h.assertTrue(wagon.countdown() == 20 * 20, "Twenty seconds on the clock, was " + wagon.countdown());
        h.assertFalse(wagon.pressButton(player, NukeFlatFreightEntity.BUTTON_PLUS_1),
                "The timer is fixed while the countdown runs");
        h.assertFalse(wagon.canPlaceItem(0, part(0)), "No part goes in while the countdown runs");

        wagon.tick();
        h.assertTrue(wagon.countdown() == 20 * 20 - 1, "The countdown runs one tick at a time, was " + wagon.countdown());

        h.assertTrue(wagon.pressButton(player, NukeFlatFreightEntity.BUTTON_ABORT), "The countdown can be stopped");
        h.assertTrue(wagon.countdown() == -1, "Nothing is counting down, was " + wagon.countdown());
        h.assertTrue(wagon.canPlaceItem(0, part(0)), "The slots open again after an abort");
        h.succeed();
    }

    private static void refusesIncomplete(GameTestHelper h) {
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        NukeFlatFreightEntity wagon = wagon(h);
        wagon.setItem(NukeFlatFreightEntity.WIRING, part(NukeFlatFreightEntity.WIRING));
        wagon.setChanged();
        h.assertFalse(wagon.isComplete(), "The wiring alone is not a bomb");
        h.assertFalse(wagon.pressButton(player, NukeFlatFreightEntity.BUTTON_START),
                "An incomplete bomb does not arm");
        h.assertTrue(wagon.countdown() == -1, "Nothing is counting down, was " + wagon.countdown());

        // pulling a part mid-countdown must disarm it
        NukeFlatMenu menu = new NukeFlatMenu(0, player.getInventory(), wagon);
        load(menu);
        wagon.pressButton(player, NukeFlatFreightEntity.BUTTON_START);
        h.assertTrue(wagon.countdown() >= 0, "The complete bomb armed");
        wagon.setItem(2, ItemStack.EMPTY); // a lens
        wagon.setChanged();
        h.assertTrue(wagon.countdown() == -1, "A missing lens stops the countdown, was " + wagon.countdown());

        // and so does taking the Gadget itself away
        wagon.setItem(2, part(2));
        wagon.setChanged();
        wagon.pressButton(player, NukeFlatFreightEntity.BUTTON_START);
        wagon.setItem(NukeFlatFreightEntity.GADGET, ItemStack.EMPTY);
        wagon.setChanged();
        h.assertFalse(wagon.gadgetInstalled(), "The Gadget is off the cradle");
        h.assertFalse(wagon.isComplete(), "No Gadget, no bomb");
        h.assertTrue(wagon.countdown() == -1, "Without the Gadget nothing counts down, was " + wagon.countdown());
        h.succeed();
    }

    private static void detonatorBinds(GameTestHelper h) {
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setShiftKeyDown(true);
        ItemStack detonator = new ItemStack(ModMissileItems.detonator.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, detonator);
        NukeFlatFreightEntity wagon = wagon(h);

        InteractionResult result = wagon.interact(player, InteractionHand.MAIN_HAND);
        h.assertTrue(result.consumesAction(), "The sneaking click binds the detonator");
        h.assertTrue(wagon.getUUID().equals(NukeFlatFreightEntity.boundWagon(player.getItemInHand(InteractionHand.MAIN_HAND))),
                "The detonator remembers the wagon");
        h.succeed();
    }

    private static void countdownGoesOff(GameTestHelper h) {
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        NukeFlatFreightEntity wagon = wagon(h);
        NukeFlatMenu menu = new NukeFlatMenu(0, player.getInventory(), wagon);
        load(menu);
        h.assertTrue(wagon.isComplete(), "The bomb is assembled");

        int radius = BombConfig.gadgetRadius;
        boolean clouds = BombConfig.enableNukeClouds;
        try {
            BombConfig.gadgetRadius = 3; // the countdown's last tick calls the real blast; keep it small
            BombConfig.enableNukeClouds = false;
            while (wagon.timerSeconds() > 0) {
                wagon.pressButton(player, NukeFlatFreightEntity.BUTTON_MINUS_10);
            }
            wagon.pressButton(player, NukeFlatFreightEntity.BUTTON_PLUS_1);
            h.assertTrue(wagon.pressButton(player, NukeFlatFreightEntity.BUTTON_START), "A one-second bomb arms");
            for (int i = 0; i < 21 && !wagon.isRemoved(); i++) {
                wagon.tick();
            }
            h.assertTrue(wagon.isRemoved(), "At zero the flat goes up with the bomb");
        } finally {
            BombConfig.gadgetRadius = radius;
            BombConfig.enableNukeClouds = clouds;
        }
        var at = wagon.position();
        var blast = h.getLevel().getEntitiesOfClass(EntityNukeExplosionMK5.class,
                new AABB(at.x - 32, at.y - 32, at.z - 32, at.x + 32, at.y + 32, at.z + 32));
        h.assertFalse(blast.isEmpty(), "The blast is in the world");
        h.assertTrue(blast.getFirst().getRadius() == 3, "With the configured radius, was " + blast.getFirst().getRadius());
        h.succeed();
    }
}
