# Mod features

## 1. Rolling stock

The mod ships hundreds of Traincraft Community Edition vehicles, but only those whose models have been
remade for the new format are available in game. The rest stay registered (old worlds load) but are hidden
from creative tabs, crafting, trading, JEI and the assembly tables.

Available stock:

| Type | Unit |
|---|---|
| diesel locomotive | ChME3 (`loco_diesel_chme3`) |
| electric locomotive | VL10 (`loco_electric_vl10`) |
| steam locomotive | Er USSR (`loco_steam_er_ussr`) |
| tender | Er USSR (`tender_er_ussr`) |
| freight cars | closed and open red-brown boxcars, grey tank car, log flat, special flat |
| track builder | tunnelling shield (`passenger_tracks_builder`) |

The remade stock has its own creative tab; the track builder stays in the main one.

## 2. Movement simulation

- Cars couple into a consist; the locomotive hauls them by their mass.
- Collisions with other stock and with blocks go through a contact solver; a collision can derail or wreck
  a train.
- Slopes slow a climb and speed a descent; locomotives are exempt from rolling back.
- Speed limits come from track type and speed signs.
- A wrecked car loses its cargo; flammable cargo catches fire.
- Movement follows every track geometry: straights, curves, switches, crossings and slopes.

## 3. Tracks

- 24 track items: straights of different lengths, turns, switches, parallel switches, crossings and slopes
  on wood, gravel and ballast.
- More than 180 track geometries, including 84 "embedded" variants laid into asphalt, gravel and similar
  blocks.
- Switch stands, manual and automatic, with redstone support.
- Signals (plain, Spanish, K-signals), speed signs, stoppers, MTC/ATO receivers and transmitters.
- Track blocks store their geometry and join their neighbouring segments.

## 4. The track builder

A rail machine that lays track and its floor and digs the tunnel:

- the tunnel template (width, height, floor material) is set in its interface;
- it consumes rails/track items and floor material from the material slots;
- it climbs and descends slopes and stops over air;
- it reports its status: working, out of fuel, out of materials, no floor, and so on;
- a chunk-loading toggle in its interface keeps the 3×3 chunks around it loaded.

## 5. Driving

- Keys for throttle, brake, reverse and the whistle; engine control.
- A cab interface with speed, boiler temperature, fuel or charge, and engine state.
- Whistle and engine sounds; chimney smoke on steam locomotives.
- Liveries and engine numbers are painted on with the paintbrush.

## 6. Chunk loading

A locomotive with the chunk loader activator and the switch on keeps the chunks around it loaded while it
works. It can be switched off in the config (`ENABLE_CHUNK_LOADING`).

## 7. Tools

| Tool | Purpose |
|---|---|
| Wrench | rotates blocks by 90° |
| Paintbrush | locomotive livery and engine number |
| Whistle | plays the whistle sound |
| Recipe book | opens the mod's recipe list |
| Admin book | rolling stock log, locking, returning stock lost in a crash |
| Track debugger | debug information about a track block |

## 8. Structures and stations

- A railway station generates in villages; the station chief sells items and rolling stock.
- The loading station, diesel generator, containers, lanterns, signals and overhead line masts are blocks
  with their own logic.
- Locomotive headlight glow is drawn as separate light blocks.

## 9. Configuration

`traincraft-common.toml` controls:

- whether steam, diesel and electric locomotives, tenders and the track builder can be placed;
- oil sand and copper ore generation;
- chunk loading;
- "real" speed (km/h matching distance covered);
- modpack balance, the split creative tab, wagon removal notices, transport logging;
- holiday skins and the chat message listing possible colours.

The `tc:config` datapack condition switches recipes with these flags.

## 10. Localisation and building

- 14 interface languages, Russian among them.
- Build: `./gradlew build` → `build/libs/tc-<version>.jar`; the NTM and Golem Core dependencies live in
  `libs/`.
