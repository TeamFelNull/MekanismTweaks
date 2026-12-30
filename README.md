# MekanismTweaks

MekanismTweaks is a Mixin mod that extends Mekanism's upgrades, enchantment support, equipment functions, multiblocks, modules, and rendering, with some bugfixes.\
Features are available as outlined below based on what each Mekanism version implements, and fully configurable except minor bugfixes.\
Settings and documentation are in `config/mekanismtweaks.cfg`. Check `MekanismTweaks.java` on GitHub for [v9](v9/src/main/java/dev/felnull/mekanismtweaks/MekanismTweaks.java), [CE](CE/src/main/java/dev/felnull/mekanismtweaks/MekanismTweaks.java) and [CEu](CEu/src/main/java/dev/felnull/mekanismtweaks/MekanismTweaks.java).\
※ Features are categorized into upgrade/enchant/misc/module/render and can be disabled per category via the first Enable* setting. These settings and module Max* settings require a restart to apply.\
※ Bulk/GabaAna/MekaTool/Ikistep features in Miscellaneous Settings, ModuleTweaker/RadialMenu tweaks in Module Settings, and all Render Settings are configurable on each client, so adjust freely as desired.


## Requirements

- Minecraft 1.12.2 Forge (developed with 14.23.5.2847)
- [MixinBooter](https://github.com/CleanroomMC/MixinBooter) (developed with 11.17)
- One of the following Mekanism versions:
  | Mekanism Version| Developed with | Features|
  | --- | --- | --- |
  | Mekanism 9.8.x | 9.8.3.390 | Extended upgrade effects scaling up to 64 (max 4096 operations per tick) with on-demand secondary fuel consumption from extra slots, Muffling for Digital Miner suppressing block break particles yielding less lag, Enchantment handling for equipment/storage/transmitter/hohlraum/Robit/etc. including modded enchantments listed below, Multiplicative effects of Efficiency and Damage Enchantments for Atomic Disassembler, Generalized rendering of flame/plasma/glint, x1.25 energy sanitization, Relieved multiblock size/shape restrictions, GabaAna Vein Mining, Ikisugized Free Runners and other miscellaneous features|
  | Mekanism CE | 9.12.18 | + Support for CE addons listed below|
  | Mekanism CEu| 10.0.5.222 | + CachedRecipe batch processing, Extended upgrade effects for Ambient Gas Collector / Organic Farm (liquid secondary fuel as well) / Recycler / CNC, Holding on Hybrid Storage, Restored Extended Vein for Atomic Disassembler (Vein Mining defaults to true), Enhanced mining preview and lightning effects, Tweaked Module Tweaker and Radial Menu including cropped module icons and supplemental mode icons, Extended module effects for Meka Fishing Rod, Support for CEu addons listed below|

Optional integrations are available with the following mods:
| Mod | Developed with| Mekanism |Features|
| --- | --- | --- | --- |
| CoFH Core | 4.6.6.1 | ALL | CoFH enchantment support, Multishot on Electric Bow and Flamethrower, Holding on equipment/storage/transmitter/hohlraum/Robit/laser/multiblock|
| Apotheosis | 1.12.5 | ALL | Balanced energy usage for extremely high level enchantments, Life Mending support, Energy substitution for durability-consuming enchantments like Nature's Blessing|
| Cyclic | 1.20.12 | ALL | Multishot (x3) and Quick Draw (x3) on Electric Bow and Flamethrower with multiplicative stacking with CoFH Multishot|
| Mekanism CE Ultimate | 9.12.18 | CE / CEu(built-in)| Extended upgrade effects for Ultimate Factories, Pigments (CE), Nutritional Liquifier, and Dimensional Stabilizer (no energy saving effect), Holding on Personal Barrel (CE)|
| Mekanism CE Nuclear | 9.12.18 | CE / CEu(built-in)| Extended upgrade effects for Isotopic Centrifuge, and Antiprotonic Nucleosynthesizer (Energy for CE, Muffling for CE/CEu), Relieved Fission Reactor size and SPS shape restrictions with Holding support, Holding on Waste Barrel, Hazmat Suit enchanting|
| Mekanism CE MekaSuit | 9.12.18 | CE / CEu(built-in)| Extended module effects up to 8 or 16 for enchantment and energy modules, Enchantment handling for modular gear with additive stacking of modules and enchantments, Meka-Tool enhancements shared with Atomic Disassembler plus extended Blasting/Vein excavation, Ikisugized Hydraulic Propulsion Unit, +1 swim speed per Hydrostatic Repulsor Unit independent of Depth Strider, Magnetic Attraction Unit attracting all pickups with enhanced player tracking|
| Mekanism CEu Multiblock Machine| —| CEu(built-in) | Extended upgrade effects for large machines albeit Thread Upgrade limits already configurable via multiblock/MAXThreadUpgrade in MekanismMultiblockMachine.cfg|
| MekanismMixinHelp| 1.10.3 | CEu | Avoid conflicts with Bait Module extension increasing cast speed to produce multiple catches per tick|
| Mekanism CEu MoreMachine | 1.10.3 | CEu | Extended upgrade effects for additional tiered machines and Replicators/Void Mineral Excavators with configurable operation limit down to `(1 + 2×tier)*ThreadUpgradesInstalled` ores/tick (default 294912 ores/tick) for Void Mineral Excavators, Holding on Wireless Stations and Waste Barrels|
| MoreMekaSuitModules | 1.3.0 | CEu | Extended module effects with appropriate energy usage up to 8 or 16 for modules originally supporting 10 units or enchantment modules and 64 for Emergency Rescue / Chaos Vortex Stabilization / Cooling (multiple uses per tick) with enhancements to Entity Display (visible beyond 80 blocks) / Automatic Attack (targeting neutral mobs and other entities, tracking projectile/pet owners, and attacking with held weapons consuming no durability but energy) / Ore Visual Enhancement (gabaana-optimized simultaneous scanning) / Impact Wave (negative trigger height for additional fall distance)|
| Mekanism EcoEnergistics| 1.5.3 | CEu | x1.25 energy sanitization for legacy energized items, Holding on storage/transmitter|
| Mekanism Extras Legacy | 1.1.5 | CEu | x1.25 energy sanitization, Holding on storage/transmitter/hohlraum/multiblocks, Extended upgrade effects for extra tier machines, Creative Upgrade always operating at maximum operations per tick, Relieved Naquadah Reactor shape restrictions|
| Draconic Evolution | 2.3.28.354 | CEu | Energy Shield Units installable up to 16|

## Speed Upgrade Effect

The speed upgrade effect is calculated as follows. [See Desmos.](https://www.desmos.com/calculator/fk7mk2t9hq)

$x = \mathrm{SpeedUpgradesInstalled}$\
$d = \mathrm{BaseTicksPerOperation}$\
$M$ = `general/UpgradeModifier` in `mekanism.cfg`\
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
$M$ = `general/UpgradeModifier` in `mekanism.cfg`\
$\mathrm{FreeUpgrades} := n = \max(m,f)$\
$\displaystyle \mathrm{SustainRate} := r = \left\{\begin{array}{cl} 0 & s=0 \\ \dfrac{1}{\max(1,m^{\log_2(1/s)}-1)} & s>0 \end{array}\right.$\
$\displaystyle \mathrm{EffectiveUpgrades} := y = \left\{\begin{array}{cl} x & x\leq n \\ n+(x-n)r & x>n \end{array}\right.$

$\mathrm{EnergyPerTick} = \mathrm{BaseEnergyPerTick}\,M^{(2m-y)/8}$\
$\displaystyle \mathrm{EnergyBuffer} = \mathrm{BaseEnergyBuffer}\left\{\begin{array}{cl} M^{y/8} & \mathrm{avoidExcessiveEnergyBuffer}=\mathrm{true} \\ M^{x/8} & \mathrm{avoidExcessiveEnergyBuffer}=\mathrm{false} \end{array}\right.$

Upgrades retain their full effect up to FreeUpgrades, beyond that effective only at SustainRate. With the default $f=8$, the first 8 upgrades are fully effective as in Mekanism, but beyond that their effects diminish depending on $s$.\
At the default $s=0.5$, the upgrade effect remains fully effective with 0/1/2 Speed Upgrades but gradually diminishes thereafter, once $m\gt f$ requiring $m^2$ Energy Upgrades to offset $m$ Speed Upgrades.

## Building

Each project uses RetroFuturaGradle 2.0.2 with Gradle 9.3.1. Run Gradle with JDK 25 via `JAVA_HOME` or IntelliJ's Gradle JVM. A Java 8 toolchain is used to compile and launch Minecraft 1.12.2 and can be downloaded automatically via the Foojay resolver.

Run the following commands in `v9`, `CE` or `CEu`:

- `./gradlew build` to build the jar in `build/libs/`.
- `./gradlew runClient` / `./gradlew runServer` to launch the development environment.
- `./gradlew idea` to generate reference sources, also prepared during Gradle sync in IntelliJ.

Mekanism dependencies are downloaded automatically from CurseMaven for v9 and CEu, and GitHub releases for CE.

Each project's `libs/compile-api-stubs.jar` contains only empty interfaces of the optional IC2, CoFH and ComputerCraft APIs implemented by Mekanism classes, allowing compilation without those dependencies.\
Also, the password-protected `libs/ikisugi_mods.7z` archive can be installed into the `run/mods` folders of all three development variants with 7-Zip by running `python -I dev/install_ikisugi_mods.py` from the repository root and entering the archive password when prompted, optionally specifying `--variant v9`, `--variant CE` or `--variant CEu` to install only into the specified variant's `run/mods` folder.

## Contributing

Mixin injection failures are logged without crashing the game, so please include the log when reporting issues.

## License

MekanismTweaks is now licensed under the [MIT License](LICENSE), having been left under the default All Rights Reserved license previously. Feel free to port it.

## Credits

Special thanks and thick kudos to aidancbrady for Mekanism, maggi373 for Mekanism CE, ARrain for Mekanism CEu, and shishen575 for porting to random Minecraft versions.\
Also thanks to Opus 5.6 as a reliable assistant with generous usage limits, GPT-6 Luna when limits are reached, and GPT-6.2 Instant for mundane tasks.
