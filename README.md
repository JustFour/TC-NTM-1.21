# Traincraft

Minecraft 1.21.1 mod built with NeoForge and Java 21.

Port of Traincraft Community Edition from Minecraft 1.7.10 to 26.2, backported to 1.21.1.

Landing page and download: [traincraft.mateuszwozniak.com](https://traincraft.mateuszwozniak.com)



## Source Sets

- `main`: railway gameplay, vehicle simulation, client rendering and bundled definitions.
- `development`: GameTests and scripted client scenarios, excluded from the published JAR.
- `test`: unit tests and resource contract tests.
- `tools`: capture orchestration, image comparison and resource generators.

## Verification

Run from this directory:

```sh
./gradlew test compileDevelopmentJava compileToolsJava runGameTestServer jar
./gradlew trackitems
./gradlew runClient
```

`trackitems` generates item resources from the track catalog. GameTests cover placement
and removal of every catalog plan, adjacent assemblies, blocked placement, switching
and locomotive operation. Unit tests do not replace visual checks in the client.

## Скриншоты / Screenshots

|  |  |
|---|---|
| [![](docs/images/fluid-loading.png)](docs/images/fluid-loading.png) | [![](docs/images/tank-car-gui.png)](docs/images/tank-car-gui.png) |
| **Интеграция жидкостей из NTM**<br>*NTM fluid integration* — ЧМЭ3 с цистерной у нефтяной вышки, заливка через наливную станцию | **Новый интерфейс цистерны**<br>*The new tank car GUI* — сырая нефть, 64 000 / 120 000 mB, масса 30 т |
| [![](docs/images/electrification.png)](docs/images/electrification.png) | [![](docs/images/nuke-flatcar.png)](docs/images/nuke-flatcar.png) |
| **Электрификация из NTM**<br>*NTM electrification* — ВЛ10 под контактной сетью у подстанции | **Вагонетка с бомбой**<br>*The bomb flatcar* — спецплатформа с Гэджетом и таймером |

## Credits

- Port to Minecraft 26.2 and NeoForge: Mateusz Woźniak
- Traincraft: Spitfire4466 and Mrbrutal
- 1.7.10 Community Edition: Bidahochi, EternalBlueFlame and NitroxydeX

The locomotives, rolling stock, models, textures and track designs come from the original
Traincraft and its Community Edition.

- [traincraft-mod.com](http://www.traincraft-mod.com)
- [CurseForge project](https://www.curseforge.com/minecraft/mc-mods/traincraft)
- [Traincraft Discord](https://discord.gg/SgpnCnK)
- [Bidahochi's FoxMods & BAP Discord](https://discord.gg/QZp59fq)

## Документация / Documentation

- [Интеграция с NTM (RU)](docs/ru/ntm-integration.md) · [NTM integration (EN)](docs/en/ntm-integration.md) — жидкости, энергия, предметы, машины и рецепты, ядерная платформа.
- [Особенности мода (RU)](docs/ru/features.md) · [Mod features (EN)](docs/en/features.md) — подвижной состав, пути, симуляция, инструменты, структуры.
