# MekanismTweaks

**Higher Consumption, Higher Performance** — this project builds the Minecraft 1.7.10 version for Mekanism CE **9.10.53**. The 1.7.10 release family has separate worktrees and Gradle builds for Mekanism 7, 8, 9 and CE; each project folder targets only its own Mekanism line.

MekanismTweaks extends Mekanism's upgrade, enchantment, machine, storage, multiblock and equipment behavior. Bug fixes are applied independently of the feature settings.

## Requirements

- Minecraft 1.7.10 with Forge 10.13.4.1614
- [Mekanism CE 9.10.53](https://github.com/Thorfusion/Mekanism-Community-Edition/releases) and its required dependencies, including ForgeMultipart and CodeChicken libraries
- [UniMixins](https://github.com/LegacyModdingMC/UniMixins) (developed with 0.3.1)

## Features

- Speed, Energy and Gas Upgrades work beyond Mekanism's default limit of 8, up to their configurable limit (64 by default). Upgrade items stack to 64, and the full stack in an upgrade slot can be installed at once.
- Machine processing can exceed one operation per tick. Each operation category has a configurable per-tick cap. Standard caps default to 4096 operations; `MaxOperationsExpScaled` defaults to 4096×512.
- Energy and gas use scale with Speed Upgrades. Surplus Energy and Gas Upgrades retain a configurable fraction of their saving effect, and Energy Upgrade buffer growth can use the same decay.
- Secondary fuel can be consumed from a machine's extra slot when its stored fuel runs short.
- Equipment, storage, transmitters and Robit receive type-based enchantments and Holding support. Equipment enchantments from other mods are handled through the same item enchantment path.
- Atomic Disassembler enchantments affect mining speed and energy use. GabaAna adds configurable vein mining, and mining actions use the player's permissions.
- Ikistep extends Free Runners and the Hydraulic Propulsion Unit with configurable step-up, sneaking, midair and jump behavior.
- Muffling reduces machine sounds and Digital Miner break particles. Digital Miner, Electric Pump, Fluidic Plenisher and Formulaic Assemblicator have separate per-tick operation caps.
- Mekanism CE's MekaSuit modules and Meka-Tool have extended module, enchantment, Blasting and Vein behavior.
- Multiblock size restrictions, selected Mekanism rendering, and other miscellaneous behavior are configurable.

## 1.7.10 build matrix

| Project | Mekanism build | Additional support in that build |
| --- | --- | --- |
| `v7` | 7.1.2 | Digital Miner, Factory and ExpScaled operation limits |
| `v8` | 8.1.7.252 | Digital Miner, Factory and ExpScaled operation limits |
| `v9` | 9.1.1.1031 | Muffling and separate operation limits for Digital Miner, Electric Pump, Fluidic Plenisher, Formulaic Assemblicator, Factories and ExpScaled machines |
| `CE` | 9.10.53 | CE modules, including MekaSuit and Meka-Tool support, plus the v9 operation and Muffling settings |

## Optional mods and CE modules

| Mod | Developed with | Integration |
| --- | --- | --- |
| CoFH Core | 3.1.4 | CoFH enchantments and Holding; Multishot on the Electric Bow and Flamethrower |
| Et Futurum Requiem | 2.6.2 | Mending and Frost Walker support for compatible Mekanism equipment |
| Mekanism CE modules | 9.10.53 | CE Ultimate, MekaSuit, Nuclear and DefenseTech modules; Meka-Tool enhancements are available with CE MekaSuit |

`config/mekanismtweaks.cfg` contains the settings and their descriptions. `src/main/java/dev/felnull/mekanismtweaks/MekanismTweaks.java` shows the settings for this Mekanism build.

## Building

Each project folder (`v7`, `v8`, `v9` or `CE`) is its own Gradle worktree. Run the commands from this project's folder. Gradle 9.3.1 runs on JDK 25; the Java 8 toolchain compiles and launches Minecraft.

- `./gradlew build` builds the jar in `build/libs/`.
- `./gradlew runClient` / `./gradlew runServer` launches the development environment.

Gradle resolves Mekanism CE 9.10.53 and its modules from its GitHub releases.

`libs/compile-api-stubs.jar` contains empty interfaces for optional IC2, CoFH and ComputerCraft APIs that Mekanism classes implement, so those APIs are not needed to compile.

## License

MekanismTweaks is now licensed under the [MIT License](LICENSE), replacing the previous Unlicense. Feel free to port it.
