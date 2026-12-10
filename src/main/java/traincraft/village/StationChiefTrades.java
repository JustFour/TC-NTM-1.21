package traincraft.village;

import java.io.IOException;
import java.io.Reader;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentPredicate;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.tags.TagLoader;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.entity.npc.VillagerTrades.ItemListing;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;

import traincraft.Traincraft;
import traincraft.vehicle.item.PlayableStock;

/** Adapts the shipped trade-set JSON to per-profession, per-rank trade lists. */
final class StationChiefTrades extends SimplePreparableReloadListener<Map<Integer, List<ItemListing>>> {
    private static final FileToIdConverter TRADES = FileToIdConverter.json("villager_trade");
    private static final FileToIdConverter SETS = FileToIdConverter.json("trade_set");

    // The shipped uniform providers use min/max; the 1.21.1 codec expects min_inclusive/max_inclusive.
    private static final Codec<UniformCount> UNIFORM_COUNT = RecordCodecBuilder.<UniformCount>create(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("type").forGetter(UniformCount::type),
            ExtraCodecs.POSITIVE_INT.fieldOf("min").forGetter(UniformCount::min),
            ExtraCodecs.POSITIVE_INT.fieldOf("max").forGetter(UniformCount::max)
    ).apply(instance, UniformCount::new)).validate(range ->
            range.type().equals(ResourceLocation.withDefaultNamespace("uniform")) && range.min() <= range.max()
                    ? DataResult.success(range) : DataResult.error(() -> "Invalid uniform trade count: " + range));
    private static final Codec<IntProvider> COUNT = Codec.withAlternative(IntProvider.POSITIVE_CODEC, UNIFORM_COUNT,
            range -> UniformInt.of(range.min(), range.max()));

    private static final Codec<TradeSet> SET_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(0, 2).fieldOf("amount").forGetter(TradeSet::amount),
            ResourceLocation.CODEC.optionalFieldOf("random_sequence").forGetter(TradeSet::sequence),
            Codec.STRING.fieldOf("trades").forGetter(TradeSet::tag)
    ).apply(instance, TradeSet::new));

    private static final Codec<TradeStack> STACK_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemStack.ITEM_NON_AIR_CODEC.fieldOf("id").forGetter(TradeStack::item),
            COUNT.optionalFieldOf("count", ConstantInt.of(1)).forGetter(TradeStack::count)
    ).apply(instance, TradeStack::new));

    private static final Codec<Trade> TRADE_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            STACK_CODEC.fieldOf("wants").forGetter(Trade::wants),
            STACK_CODEC.fieldOf("gives").forGetter(Trade::gives),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("max_uses", 4).forGetter(Trade::maxUses),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("xp", 1).forGetter(Trade::xp),
            Codec.FLOAT.optionalFieldOf("reputation_discount", 0.0F).forGetter(Trade::priceMultiplier)
    ).apply(instance, Trade::new));

    // NeoForge posts VillagerTradesEvent with this same registry snapshot after the reload listeners finish.
    private static final Map<RegistryAccess, Map<Integer, List<ItemListing>>> RELOADS =
            Collections.synchronizedMap(new WeakHashMap<>());

    private final RegistryAccess registries;

    StationChiefTrades(RegistryAccess registries) {
        this.registries = registries;
    }

    static Map<Integer, List<ItemListing>> forReload(RegistryAccess registries) {
        return RELOADS.getOrDefault(registries, Map.of());
    }

    @Override
    protected Map<Integer, List<ItemListing>> prepare(ResourceManager resources, ProfilerFiller profiler) {
        Map<ResourceLocation, Resource> trades = TRADES.listMatchingResources(resources);
        // Use tag merging (including the rank 5 union); keep entries distinct by ID, not by offer contents.
        var loader = new TagLoader<ResourceLocation>(id -> trades.containsKey(TRADES.idToFile(id))
                ? Optional.of(id) : Optional.empty(), "tags/villager_trade");
        Map<ResourceLocation, Collection<ResourceLocation>> tags = loader.loadAndBuild(resources);
        Map<ResourceLocation, Optional<Trade>> decoded = new HashMap<>();
        Map<Integer, List<ItemListing>> ranks = new HashMap<>();
        DynamicOps<JsonElement> ops = registries.createSerializationContext(JsonOps.INSTANCE);
        for (int level = 1; level <= 5; level++) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Traincraft.MODID, "station_chief/level_" + level);
            Optional<TradeSet> definition = resources.getResource(SETS.idToFile(id)).flatMap(resource -> read(SET_CODEC, ops, id, resource));
            if (definition.isEmpty() || definition.get().amount() == 0) {
                continue;
            }
            TradeSet set = definition.get();
            ResourceLocation tag = set.tag().startsWith("#") ? ResourceLocation.tryParse(set.tag().substring(1)) : null;
            Collection<ResourceLocation> entries = tag == null ? null : tags.get(tag);
            if (entries == null) {
                Traincraft.LOGGER.warn("No resolved villager trade tag {} for station chief set {}", set.tag(), id);
                continue;
            }
            List<ItemListing> listings = entries.stream()
                    .flatMap(key -> decoded.computeIfAbsent(key, trade -> read(TRADE_CODEC, ops, trade, trades.get(TRADES.idToFile(trade)))).stream())
                    // no stock whose model is not remade, whichever rank offers it
                    .filter(trade -> PlayableStock.playable(trade.gives().item().value()))
                    .map(trade -> trade.listing(set.sequence()))
                    .toList();
            // Vanilla selects up to two distinct listings. One wrapper implements a one-offer override.
            if (set.amount() == 1 && listings.size() > 1) {
                ranks.put(level, List.of((entity, random) -> listings.get(random.nextInt(listings.size())).getOffer(entity, random)));
            } else {
                ranks.put(level, listings);
            }
        }
        return Map.copyOf(ranks);
    }

    @Override
    protected void apply(Map<Integer, List<ItemListing>> ranks, ResourceManager resources, ProfilerFiller profiler) {
        RELOADS.put(registries, ranks);
    }

    private static <T> Optional<T> read(Codec<T> codec, DynamicOps<JsonElement> ops, ResourceLocation id, Resource resource) {
        try (Reader reader = resource.openAsReader()) {
            JsonElement json = JsonParser.parseReader(reader);
            DataResult<T> result = codec.parse(ops, json);
            result.error().ifPresent(error -> Traincraft.LOGGER.warn("Invalid station chief trade data {} from {}: {}",
                    id, resource.sourcePackId(), error.message()));
            return result.result();
        } catch (IOException | JsonParseException e) {
            Traincraft.LOGGER.warn("Could not read station chief trade data {} from {}", id, resource.sourcePackId(), e);
            return Optional.empty();
        }
    }

    private record UniformCount(ResourceLocation type, int min, int max) {}

    private record TradeSet(int amount, Optional<ResourceLocation> sequence, String tag) {}

    private record TradeStack(Holder<Item> item, IntProvider count) {}

    private record Trade(TradeStack wants, TradeStack gives, int maxUses, int xp, float priceMultiplier) {
        ItemListing listing(Optional<ResourceLocation> sequence) {
            return (entity, random) -> {
                var countRandom = entity.level() instanceof ServerLevel level && sequence.isPresent()
                        ? level.getRandomSequence(sequence.get()) : random;
                return new MerchantOffer(
                        new ItemCost(wants.item(), wants.count().sample(countRandom), DataComponentPredicate.EMPTY),
                        new ItemStack(gives.item(), gives.count().sample(countRandom)),
                        maxUses, xp, Math.max(0.0F, priceMultiplier));
            };
        }
    }
}
