package traincraft.village;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import com.google.common.collect.ImmutableSet;
import com.mojang.datafixers.util.Pair;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades.ItemListing;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import traincraft.Traincraft;
import traincraft.production.MachineKind;
import traincraft.production.ProductionRegistry;

/**
 * CE's village train station and its station chief. The station goes into every vanilla village
 * house pool at server start, because a datapack can only replace a pool, not add to one.
 */
@EventBusSubscriber(modid = Traincraft.MODID)
public final class VillageRegistry {

    public static final ResourceLocation STATION = ResourceLocation.fromNamespaceAndPath(Traincraft.MODID, "village/station");
    public static final int STATION_WEIGHT = 2;
    public static final List<String> VILLAGES = List.of("plains", "desert", "savanna", "snowy", "taiga");
    private static final Set<StructureTemplatePool> PATCHED_POOLS = Collections.newSetFromMap(new WeakHashMap<>());

    public static final DeferredRegister<PoiType> POI_TYPES = DeferredRegister.create(Registries.POINT_OF_INTEREST_TYPE, Traincraft.MODID);
    public static final DeferredRegister<VillagerProfession> PROFESSIONS = DeferredRegister.create(Registries.VILLAGER_PROFESSION, Traincraft.MODID);

    public static final ResourceKey<PoiType> STATION_CHIEF_POI = ResourceKey.create(Registries.POINT_OF_INTEREST_TYPE, ResourceLocation.fromNamespaceAndPath(Traincraft.MODID, "station_chief"));

    public static final DeferredHolder<PoiType, PoiType> STATION_CHIEF_JOB_SITE = POI_TYPES.register("station_chief",
            () -> new PoiType(Set.copyOf(ProductionRegistry.BLOCKS.get(MachineKind.WORKBENCH).get().getStateDefinition().getPossibleStates()), 1, 1));

    public static final DeferredHolder<VillagerProfession, VillagerProfession> STATION_CHIEF = PROFESSIONS.register("station_chief",
            () -> new VillagerProfession(
                    "station_chief",
                    poi -> poi.is(STATION_CHIEF_POI),
                    poi -> poi.is(STATION_CHIEF_POI),
                    ImmutableSet.of(),
                    ImmutableSet.of(),
                    null));

    private VillageRegistry() {}

    public static void register(IEventBus bus) {
        POI_TYPES.register(bus);
        PROFESSIONS.register(bus);
    }

    @SubscribeEvent
    static void addTradeReloadListener(AddReloadListenerEvent event) {
        event.addListener(new StationChiefTrades(event.getRegistryAccess()));
    }

    @SubscribeEvent
    static void addStationChiefTrades(VillagerTradesEvent event) {
        if (event.getType() != STATION_CHIEF.get()) {
            return;
        }
        Map<Integer, List<ItemListing>> listings = StationChiefTrades.forReload(event.getRegistryAccess());
        listings.forEach((level, offers) -> event.getTrades().get(level.intValue()).addAll(offers));
    }

    @SubscribeEvent
    static void addStations(ServerAboutToStartEvent event) {
        var registries = event.getServer().registryAccess();
        Registry<StructureTemplatePool> pools = registries.registryOrThrow(Registries.TEMPLATE_POOL);
        Holder<StructureProcessorList> processors = registries.registryOrThrow(Registries.PROCESSOR_LIST)
                .getHolderOrThrow(ResourceKey.create(Registries.PROCESSOR_LIST, ResourceLocation.withDefaultNamespace("empty")));
        StructurePoolElement station = StructurePoolElement.legacy(STATION.toString(), processors).apply(StructureTemplatePool.Projection.RIGID);
        for (String village : VILLAGES) {
            StructureTemplatePool pool = pools.get(ResourceLocation.withDefaultNamespace("village/" + village + "/houses"));
            if (pool == null || !PATCHED_POOLS.add(pool)) {
                continue;
            }
            List<Pair<StructurePoolElement, Integer>> templates = new ArrayList<>(pool.rawTemplates);
            templates.add(Pair.of(station, STATION_WEIGHT));
            pool.rawTemplates = templates;
            for (int i = 0; i < STATION_WEIGHT; i++) {
                pool.templates.add(station);
            }
        }
    }
}
