# NTM-Continuum integration

The mod brings no power generation or petrochemistry of its own: electricity, fluids, fuel, steel, polymers
and part of the production chain come from NTM-Continuum (`hbm`). This page lists every point where
Traincraft uses NTM's systems, with the numbers taken from the code.

## 1. Fluids

### 1.1 Diesel locomotives

The locomotive's fuel tank is a `FluidTankNTM`. Accepted fuels:

- `hbm:diesel` — plain diesel;
- `hbm:diesel_crack`, `hbm:diesel_reform`, `hbm:diesel_crack_reform` — cracked and reformed grades;
- `hbm:kerosene` — kerosene, standing in for Traincraft's old refined fuel.

Refuelling works three ways:

1. an NTM fluid container (a canister and the like) in the fuel slot — 1000 mB per pass;
2. the fluid loading station under the track;
3. a coupled fuel tank car (B-unit): the locomotive draws 100 mB from it every ten ticks.

Consumption follows the fuel's NTM combustion energy (`FT_Combustible`), not its name: the higher the
energy, the fewer millibuckets a given distance costs. Reformed diesel lasts about 2.5 times as long as
plain diesel per bucket, kerosene about 2.8 times. Tank capacity comes from the locomotive's spec.

### 1.2 Steam locomotives and tenders

- The boiler is an NTM tank of `hbm:water`, filled by the loading station or drawn from the tender at
  100 mB per tick.
- The firebox takes coal-type fuel only, by the `tc:steam_fuel` item tag: coal, charcoal and NTM's coke,
  lignite, briquettes and coal powders. Wood, planks and lava do not burn.
- A tender has 16 slots, slot 0 being water; the rest carry coal. The station fills the tender's tank too.

### 1.3 Tank cars

The car's tank is a `FluidTankNTM`; its slots work like an NTM tank's: a fluid identifier sets the cargo
type, full containers drain into the tank, empty containers fill from it.

The `CarFluids` rules:

| Car | What it carries |
|---|---|
| ordinary tank car | any fluid except hazardous ones |
| hazardous-cargo car | only molten (≥ 1000 °C) and highly corrosive fluids |
| B-unit (fuel car) | locomotive fuel only: every diesel grade and kerosene |

No car carries antimatter: NTM's own tanks detonate with it. A wrecked or blasted car loses its cargo,
and a flammable cargo sets its surroundings on fire. Cars expose a NeoForge `IFluidHandler`, so pipes and
other mods can see them.

### 1.4 Fluid loading station

The block sits under the track, with NTM duct ports (`IFluidStandardTransceiverMK2`) on its sides.

- buffer: 16 000 mB; up to 1000 mB per tick between buffer and car;
- it only serves a car that has stopped (slower than 0.01 blocks a tick);
- modes: fill (network → car) and drain (car → network);
- it emits a redstone signal when the car is full (fill) or empty (drain);
- a fluid the next car will not take can be dumped from the buffer.

The station serves tank cars, tenders, steam locomotives (water) and diesel locomotives (fuel).

### 1.5 Retired items

Traincraft's old items are replaced by NTM ones. They stay registered so old worlds load, are hidden from
the creative tabs and JEI, and are swapped for their replacements on a player's first tick:

| Old (Traincraft) | Replacement |
|---|---|
| `tc:steel_ingot` | `hbm:ingot_steel` |
| `tc:steel_dust` | `hbm:powder_steel` |
| `tc:coal_dust` | `hbm:powder_coal` |
| `tc:graphite` | `hbm:ingot_graphite` |
| `tc:raw_plastic` | `hbm:ingot_polymer` |
| `tc:fine_copper_wire` | `hbm:wire_fine_copper` |
| `tc:electronic_circuit` | `hbm:circuit_analog` |
| `tc:empty_canister` | `hbm:canister_empty` |
| `tc:copper_ingot` / `tc:copper_ore` | vanilla `minecraft:copper_ingot` / `copper_ore` |
| `tc:oil_sands` / `tc:petroleum_ore` | `hbm:ore_oil_sand` / `hbm:oil_tar_crude` |
| `tc:diesel` / `tc:refined_fuel` | NTM canisters of diesel / kerosene |
| `tc:diesel_bucket` / `tc:refined_fuel_bucket` | NTM buckets of diesel / kerosene |

Retired machines (the old hearth, distillation tower, water wheel, windmill and diesel generator) come
apart into some of their parts when swapped.

## 2. Energy

### 2.1 Overhead line

The overhead wire block (`tc:overhead_wire`) is an NTM pylon, not a wire of its own. It joins the power
grid only through NTM wire strung with the wiring tool — to other masts or to a substation, up to 12 blocks
away. A cable or machine simply placed against it does not feed it.

- each mast holds its own buffer of 20 000 HE, which the grid keeps full;
- a double-track variant serves two tracks at once.

### 2.2 Electric locomotive

An electric locomotive carries its own accumulator and draws from:

1. the overhead line above it, through its pantograph (about a second to raise);
2. an NTM energy store or generator directly under the track;
3. an NTM battery in the locomotive's slot.

Draw:

- 0.6 HE per tick per horsepower, clamped to 1000–5000 HE per tick;
- idling with the engine on, one twentieth of that;
- the accumulator holds 2400 ticks (two minutes) of running;
- it charges at up to twice its draw.

There is no boiler and no overheating: an electric locomotive is hot at once.

## 3. Items and materials

Production uses NTM items: `hbm:motor`, `hbm:circuit_advanced`, plates from the `c:plates/steel` and
`c:plates/iron` tags, and more. Steelmaking and chemistry live in NTM, so parts, cars and locomotives are
built from NTM materials rather than the mod's own ores.

## 4. Machines and recipes

### 4.1 The mod's own machines

| Machine | What it does |
|---|---|
| Train workbench | basic 3×3 recipes |
| Assembly tables I–III | parts and locomotives; a recipe needs a table of its tier or higher |
| Open hearth furnace | iron + graphite + coal → an NTM steel ingot, 1000 ticks |
| Distillation tower | wheat + coal → 1000 mB of diesel in 400 ticks; fills canisters |

Machine recipes are JSON files under `data/tc/recipe/**`, type `tc:machine`:

```json
{
  "type": "tc:machine",
  "machine": "assembly_table_iii",
  "inputs": [
    { "slot": 0, "ingredient": { "item": "tc:controls" }, "count": 2 }
  ],
  "result": { "id": "tc:loco_electric_vl10", "count": 1 },
  "duration": 0,
  "chance": 1,
  "diesel": 0,
  "tier": 3
}
```

Empty slots are significant: a recipe matches only an exact input layout.

### 4.2 NTM assembly machine

The basic track recipes moved from the crafting table to NTM's assembly machine (`hbm:assembly_machine`).
They are 24 files under `data/hbm/recipe/assembly_machine/tc_track_*.json`:

```json
{
  "type": "hbm:assembly_machine",
  "name": "tc.track_small_straight_1",
  "input_items": [
    { "ingredient": "tc:bolt", "count": 2 },
    { "ingredient": "minecraft:iron_ingot", "count": 4 },
    { "ingredient": "#minecraft:planks", "count": 1 }
  ],
  "input_fluids": [{ "type": "hbm:heatingoil", "amount": 250 }],
  "output_items": [{ "id": "tc:track_small_straight", "count": 16 }],
  "duration": 100,
  "power": 100,
  "order": 120256
}
```

Every recipe asks for **250 mB of mazut** (`hbm:heatingoil`). Tracks come out in the same batches as
before; the track-upgrade recipes in the train workbench are unchanged.

## 5. The nuclear flat

The special flat (`tc:freight_nuke_flat`) carries NTM's Gadget. The Gadget goes in first, and the six assembly
slots take the wiring, four explosive lenses and the core — the same six the Gadget block has. An
incomplete bomb will not detonate.

It can go off:

- on the wagon desk's timer;
- from an NTM detonator bound to the wagon with a sneak-click: a plain click then sets it off wherever the
  wagon is;
- when the wagon is wrecked in a collision.

The blast radius comes from NTM's bomb config; the mod sets none of its own.

## 6. Other compatibility

- **JEI**: retired items and unreachable rolling stock are hidden from ingredient and recipe lists; NTM's
  own recipes are untouched.
- **Villages**: the station chief trades from the JSON sets under `data/tc/trade_set` and
  `villager_trade`, filtered so unreachable rolling stock is never offered.
- **Datapack conditions**: `tc:config` switches recipes on and off with the config flags
  (`ENABLE_FUEL_ORES_SPAWN`, `ENABLE_COPPER_SPAWN`, `MAKE_MODPACKS_GREAT_AGAIN`,
  `DISABLE_TRAIN_WORKBENCH`).
- **Saves**: old worlds load, retired items are swapped, and rolling stock NBT still reads its old keys.
