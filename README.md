# MekanismTweaks

MekanismTweaks is a Mixin mod that extends Mekanism's upgrades, enchantment support, equipment functions, multiblocks, modules, and rendering, with some bugfixes.\
Features are available as outlined below based on what each Mekanism version implements, and fully configurable except minor bugfixes.\
Settings and documentation are in `config/mekanismtweaks.cfg`. Check `MekanismTweaks.java` on GitHub for [v7](versions/1.7.10/v7/src/main/java/dev/felnull/mekanismtweaks/MekanismTweaks.java), [v8](versions/1.7.10/v8/src/main/java/dev/felnull/mekanismtweaks/MekanismTweaks.java), [v9](versions/1.7.10/v9/src/main/java/dev/felnull/mekanismtweaks/MekanismTweaks.java) and [CE](versions/1.7.10/CE/src/main/java/dev/felnull/mekanismtweaks/MekanismTweaks.java).\
※ Features are categorized into upgrade/enchant/misc/module/render and can be disabled per category via the first Enable* setting. These settings and module Max* settings require a restart to apply.\
※ Bulk/GabaAna/MekaTool/Ikistep features in Miscellaneous Settings, ModuleTweaker/RadialMenu tweaks in Module Settings, and all Render Settings are configurable on each client, so adjust freely as desired.


## Requirements

- Minecraft 1.7.10 Forge (developed with 10.13.4.1614)
- [UniMixins](https://github.com/LegacyModdingMC/UniMixins) (developed with 0.3.1)
- One of the following Mekanism versions:
  | Mekanism Version | Developed with | Features |
  | --- | --- | --- |
  | Mekanism 7.1.x | 7.1.2 | Extended Speed and Energy Upgrade effects up to 64, bulk upgrade handling, configurable operation caps (4096 per tick by default, 4096×512 for ExpScaled), enchantment and Holding support, Atomic Disassembler enchantment scaling, GabaAna Vein Mining with Extended Vein backported for the Atomic Disassembler, Ikistep and miscellaneous features |
  | Mekanism 8.1.x | 8.1.7.252 | Extended Speed, Energy and Gas Upgrade effects up to 64, bulk upgrade handling, gas-use scaling, configurable operation caps (4096 per tick by default, 4096×512 for ExpScaled), enchantment and Holding support, Atomic Disassembler enchantment scaling, GabaAna Vein Mining with Extended Vein backported for the Atomic Disassembler, Ikistep and miscellaneous features |
  | Mekanism 9.1.x | 9.1.1.1031 | Extended Speed, Energy and Gas Upgrade effects up to 64, bulk upgrade handling, gas-use scaling, Muffling, separate operation caps for Digital Miner/Electric Pump/Fluidic Plenisher/Formulaic Assemblicator/Factories/ExpScaled machines, enchantment and Holding support, Atomic Disassembler enchantment scaling, GabaAna Vein Mining with Extended Vein backported for the Atomic Disassembler, Ikistep and miscellaneous features |
  | Mekanism CE | 9.10.53 | Extended Speed, Energy and Gas Upgrade effects up to 64, bulk upgrade handling, gas-use scaling, Muffling, separate operation caps for Digital Miner/Electric Pump/Fluidic Plenisher/Formulaic Assemblicator/Factories/ExpScaled machines, CE modules, extended MekaSuit/Meka-Tool support listed below, and GabaAna Vein Mining with Extended Vein backported for the Atomic Disassembler |

Optional integrations are available with the following mods:

| Mod | Developed with | Mekanism | Features |
| --- | --- | --- | --- |
| CoFH Core | 3.1.4 | ALL | CoFH enchantment support, Multishot on Electric Bow and Flamethrower, Holding on equipment/storage/transmitter/hohlraum/Robit/laser/multiblock |
| Et Futurum Requiem | 2.6.2 | ALL | Mending and Frost Walker support for compatible Mekanism equipment |
| Mekanism CE Ultimate | 9.10.53 (built-in) | CE | Extended upgrade effects for Ultimate Factories and the Pigment Mixer |
| Mekanism CE Nuclear | 9.10.53 (built-in) | CE | Extended upgrade effects for the Isotopic Centrifuge, relieved Fission Reactor size and SPS shape restrictions with Holding support, Holding on Waste Barrels, and Hazmat Suit enchanting |
| Mekanism CE MekaSuit | 9.10.53 (built-in) | CE | Extended module effects, additive enchantment stacking, Meka-Tool improvements, Ikistep for the Hydraulic Propulsion Unit, and Hydrostatic Repulsor and Magnetic Attraction enhancements |
| Mekanism CE DefenseTech | 9.10.53 (built-in) | CE | x1.25 energy sanitization for legacy energized items |

## Speed Upgrade Effect

The speed upgrade effect is calculated as follows. [See Desmos.](https://www.desmos.com/calculator/fk7mk2t9hq)

$x = \mathrm{SpeedUpgradesInstalled}$\
$d = \mathrm{BaseTicksPerOperation}$\
$M$ = Mekanism's `maxUpgradeMultiplier`\
$\mathrm{SpeedFraction} := f = x/8$\
$\mathrm{DefaultTicksRequired} := T = d\,M^{-f}$\
$\displaystyle \mathrm{TicksRequired} = \left\{\begin{array}{cl} \lfloor T\rfloor & T\gt2 \\ -\left\lceil20\left(\dfrac{2^{\max(\log_M(d/2)+1-f,\,0)}}{T}-1\right)\right\rceil & T\leq2 \end{array}\right.$

Negative ticks translate into excess progress at one additional operation per 20 progress, allowing Energized Smelter with 16/32/48/64 Speed Upgrades to reach 1/50/5000/500000 operations per tick.\
Actual processing stops when no further operation is possible or the respective `MaxOperations*` limit is reached, while energy is consumed at the full processing rate.

## Energy/Gas Upgrade Effect

The energy/gas upgrade effect is calculated as follows. [See Desmos.](https://www.desmos.com/calculator/bc5e1bd598)

$m = \mathrm{SpeedUpgradesInstalled}$\
$x = \mathrm{EnergyUpgradesInstalled}$ or $\mathrm{GasUpgradesInstalled}$\
$f = \mathrm{freeEnergy}$ or $\mathrm{freeGas}$\
$s = \mathrm{sustEnergy}$ or $\mathrm{sustGas}$\
$M$ = Mekanism's `maxUpgradeMultiplier`\
$\mathrm{FreeUpgrades} := n = \max(m,f)$\
$\displaystyle \mathrm{SustainRate} := r = \left\{\begin{array}{cl} 0 & s=0 \\ \dfrac{1}{\max(1,m^{\log_2(1/s)}-1)} & s>0 \end{array}\right.$\
$\displaystyle \mathrm{EffectiveUpgrades} := y = \left\{\begin{array}{cl} x & x\leq n \\ n+(x-n)r & x>n \end{array}\right.$

$\mathrm{EnergyPerTick} = \mathrm{BaseEnergyPerTick}\,M^{(2m-y)/8}$\
$\displaystyle \mathrm{EnergyBuffer} = \mathrm{BaseEnergyBuffer}\left\{\begin{array}{cl} M^{y/8} & \mathrm{avoidExcessiveEnergyBuffer}=\mathrm{true} \\ M^{x/8} & \mathrm{avoidExcessiveEnergyBuffer}=\mathrm{false} \end{array}\right.$

Upgrades retain their full effect up to FreeUpgrades, beyond that effective only at SustainRate. With the default $f=8$, the first 8 upgrades are fully effective as in Mekanism, but beyond that their effects diminish depending on $s$.\
At the default $s=0.5$, the upgrade effect remains fully effective with 0/1/2 Speed Upgrades but gradually diminishes thereafter, once $m\gt f$ requiring $m^2$ Energy Upgrades to offset $m$ Speed Upgrades.\
Gas Upgrades use the same calculation in Mekanism 8, 9 and CE; Mekanism 7 does not extend Gas Upgrades.

## Building

Each project uses GTNHGradle with Gradle 9.3.1. Run Gradle with JDK 25 via `JAVA_HOME` or IntelliJ's Gradle JVM. A Java 8 toolchain compiles and launches Minecraft 1.7.10.

Run the following commands in `versions/1.7.10/v7`, `v8`, `v9` or `CE`:

- `./gradlew build` to build the jar in `build/libs/`.
- `./gradlew runClient` / `./gradlew runServer` to launch the development environment.

After building all four projects, run `python -I dev/bundle.py 1.7.10` from the repository root to create the jar containing all four Mekanism variants in `bundle/build/`.

Gradle resolves Mekanism 7.1.2 from its GitHub release, Mekanism 9.1.1.1031 from CurseForge, and Mekanism CE 9.10.53 from its GitHub releases. Mekanism 8.1.7.252 is no longer distributed by its original site; place its Mekanism, Generators and Tools jars in `versions/1.7.10/v8/libs/` to build that project.

Mekanism, Generators and Tools dependencies are development-only and are not included in the MekanismTweaks jar.

Each project's `libs/compile-api-stubs.jar` contains only empty interfaces for optional IC2, CoFH and ComputerCraft APIs implemented by Mekanism classes, allowing compilation without those dependencies.

## Contributing

Mixin injection failures are logged without crashing the game, so please include the log when reporting issues.

## License

MekanismTweaks is now licensed under the [MIT License](LICENSE), replacing the previous Unlicense. Feel free to port it.

## Credits

Special thanks and thick kudos to aidancbrady for Mekanism, maggi373 for Mekanism CE, and shishen575 for porting to random Minecraft versions.\
Also thanks to Opus 5.6 as a reliable assistant with generous usage limits, GPT-6 Luna when limits are reached, and GPT-6.2 Instant for mundane tasks.
