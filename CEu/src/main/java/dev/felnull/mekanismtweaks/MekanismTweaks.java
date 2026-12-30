package dev.felnull.mekanismtweaks;

import dev.felnull.mekanismtweaks.misc.AdditionalBlockTags;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerContinuousMining;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerParticles;
import dev.felnull.mekanismtweaks.misc.Bulk;
import dev.felnull.mekanismtweaks.misc.GabaAna;
import dev.felnull.mekanismtweaks.misc.Ikistep;
import dev.felnull.mekanismtweaks.misc.Lightning;
import dev.felnull.mekanismtweaks.misc.MiningEffects;
import dev.felnull.mekanismtweaks.misc.OreVisualScan;
import dev.felnull.mekanismtweaks.misc.PickBlockMessage;
import dev.felnull.mekanismtweaks.module.MekanismTextureTweaks;
import dev.felnull.mekanismtweaks.module.Magnet;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.launchwrapper.Launch;
import net.minecraftforge.fml.client.event.ConfigChangedEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;
import net.minecraftforge.fml.relauncher.Side;
import zone.rong.mixinbooter.IEarlyMixinLoader;

import javax.annotation.Nullable;
import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@Mod(modid = "mekanismtweaks", dependencies = "required-after:mixinbooter;required-before:mekanism", guiFactory = "dev.felnull.mekanismtweaks.ConfigGuiFactory")
@Mod.EventBusSubscriber
@IFMLLoadingPlugin.Name("mekanismtweaks")
public class MekanismTweaks implements IFMLLoadingPlugin, IEarlyMixinLoader {

    /**
     * Config
     */
    public static boolean enableExtendedUpgrade;
    public static int maxSpeed;
    public static int maxEnergy;
    public static int maxGas;
    public static int maxMuffling;
    public static int freeEnergy;
    public static int freeGas;
    public static float sustEnergy;
    public static float sustGas;
    public static boolean avoidExcessiveEnergyBuffer;
    public static boolean useUnconvertedSecondaryFuel;
    public static int maxOperationsDigitalMiner;
    public static int maxOperationsPump;
    public static int maxOperationsPlenisher;
    public static int maxOperationsFormulaicAssemblicator;
    public static int maxOperationsVoidMineralExcavator;
    public static int maxOperationsRecipe;
    public static int maxOperationsExpScaled;
    public static boolean enableMekanismEnchant;
    public static int enchantability;
    public static boolean bookEnchantable;
    public static boolean allowAxeEnchantPaxel;
    public static boolean allowSwordEnchantAtomicDisassembler;
    public static boolean allowSuitableEnchantRobit;
    public static boolean allowAdditiveEnchantModularGear;
    public static boolean enableEfficiencyAtomicDisassembler;
    public static boolean enableDamageAtomicDisassembler;
    public static boolean enableUnbreaking;
    public static boolean enableInfinityProjectile;
    public static boolean enableInfinityHohlraum;
    public static boolean enableMending;
    public static int energyPerXp;
    public static int fluidPerXp;
    public static boolean allowMendingEnergyStorage;
    public static boolean allowMendingFluidStorage;
    public static boolean enableHolding;
    public static boolean allowHoldingInductionMatrix;
    public static boolean allowHoldingLasers;
    public static boolean allowHoldingMultiblockHousing;
    public static boolean allowHoldingSalinationController;
    public static boolean allowHoldingReactorController;
    public static boolean allowHoldingSteamParts;
    public static boolean allowHoldingFissionFuel;
    public static boolean allowHoldingSuperchargedCoil;
    public static boolean enableMultishot;
    public static boolean enableFlameLevels;
    public static boolean enableMiscFeatures;
    public static boolean bulkInstallEight;
    public static boolean bulkRemoveEight;
    public static boolean sanitizeEnergyStorage;
    public static boolean unlimitDynamicTank;
    public static boolean unlimitThermalEvaporationPlant;
    public static boolean unlimitInductionMatrix;
    public static boolean unlimitIndustrialTurbine;
    public static boolean unlimitThermoelectricBoiler;
    public static boolean unlimitFissionReactor;
    public static boolean unlimitFusionReactor;
    public static boolean unlimitSPS;
    public static boolean flamethrowerIgnoreInvulnerability;
    public static boolean playerActionFlamethrower;
    public static boolean playerActionDigitalMiner;
    public static boolean playerActionAtomicDisassembler;
    public static boolean atomicDisassemblerAdaptive;
    public static boolean atomicDisassemblerMidair;
    public static int atomicDisassemblerNeighborRange;
    public static int atomicDisassemblerMiningRange;
    public static boolean atomicDisassemblerUnifiedVeinCalc;
    public static boolean enableGabaAna;
    public static boolean gabaAnaDisassembler;
    public static boolean gabaAnaVein;
    public static boolean gabaAnaExpansion;
    public static boolean gabaAnaDepthFirst;
    public static boolean gabaAnaGather;
    public static int gabaAnaParticleLimit;
    public static boolean mekaToolSelectiveBlasting;
    public static boolean mekaToolSelectiveVeinBlasting;
    public static boolean mekaToolBlastingZeroHardness;
    public static double mekaToolBlastingTrim;
    public static boolean enableAdditionalBlockTags;
    public static boolean freeRunnersMitigatedFallDamage;
    public static boolean enableIkistep;
    public static int ikistepScale;
    public static boolean ikistepSneaking;
    public static boolean ikistepLowest;
    public static boolean ikistepMidair;
    public static int ikistepAutoHeight;
    public static int energyUsageIkistep;
    public static int energyUsageMidair;
    public static boolean enableExtendedModule;
    public static boolean moduleTweakerTweaks;
    public static int maxMiningSpeed;
    public static int maxBlasting;
    public static int veinSizePerBlasting;
    public static int neighborRangePerBlasting;
    public static int maxVein;
    public static int veinSizePerRange;
    public static boolean radialMenuTweaks;
    public static int maxMagnet;
    public static int energyUsageEntityDisplay;
    public static int maxKillAura;
    public static int energyUsageKillAura;
    public static int maxXray;
    public static int energyUsageXray;
    public static int maxImpactWave;
    public static int energyUsageImpactWave;
    public static int maxAttack;
    public static int maxFarming;
    public static int maxVision;
    public static int maxElectrolytic;
    public static int maxJetpack;
    public static int maxSprint;
    public static int maxSneaking;
    public static int maxSwim;
    public static int maxJump;
    public static int maxFortune;
    public static int maxLooting;
    public static int maxKnockback;
    public static int maxFrostWalker;
    public static int maxLuck;
    public static int maxLure;
    public static boolean enchantingModuleXPEnergyCalc;
    public static int maxEnergyUnit;
    public static int maxSolar;
    public static int maxGeothermal;
    public static int maxExecution;
    public static int energyUsageExecution;
    public static int maxCounterattack;
    public static int energyUsageCounterattack;
    public static int maxEnergyShield;
    public static int maxPower;
    public static int energyUsagePower;
    public static int maxHP;
    public static int energyUsageHP;
    public static int maxEmergencyRescue;
    public static int maxCooling;
    public static int energyUsageCooling;
    public static int maxChaosVortex;
    public static int energyUsageChaosVortex;
    public static int energyUsageHealthRegeneration;
    public static int maxMultipleCatching;
    public static boolean enableRenderTweaks;
    public static boolean unlitFlame;
    public static boolean unlitPlasma;
    public static float plasmaSize;
    public static float plasmaTemperatureDependence;
    public static float plasmaPulse;
    public static float plasmaRotation;
    public static float glintVanillaItemSpeed;
    public static float glintVanillaItemScale;
    public static float glintVanillaArmorSpeed;
    public static float glintVanillaArmorScale;
    public static boolean glintMekanismGlintTexture;
    public static float glintMekanismGlintTextureSpeed;
    public static float glintMekanismGlintTextureScale;
    public static boolean glintMekanismOwnTexture;
    public static boolean glintMekanismOwnTextureGlint;
    public static boolean glintMekanismOwnTexturePurple;
    public static float glintMekanismOwnTextureSpeed;
    public static float glintMekanismOwnTextureScale;
    public static boolean glintVanillaOwnTexture;
    public static float glintVanillaOwnTextureItemSpeed;
    public static float glintVanillaOwnTextureItemScale;
    public static float glintVanillaOwnTextureArmorSpeed;
    public static float glintVanillaOwnTextureArmorScale;

    public static final OrderedConfiguration config = new OrderedConfiguration(new File(Launch.minecraftHome, "config/mekanismtweaks.cfg"));

    static {
        loadConfig(); // Before the mixin plugin reads each category's Enable setting.
    }

    @SubscribeEvent
    public static void reloadConfig(ConfigChangedEvent.OnConfigChangedEvent event) {
        if (!event.getModID().equals("mekanismtweaks")) return;
        boolean previousRadialMenuTweaks = radialMenuTweaks, previousModuleTweakerTweaks = moduleTweakerTweaks;
        loadConfig();
        if ((radialMenuTweaks != previousRadialMenuTweaks || moduleTweakerTweaks != previousModuleTweakerTweaks) && FMLCommonHandler.instance().getSide().isClient()) MekanismTextureTweaks.refresh();
        ServerSettings.apply(); // Still the server's over this client's own while it plays on one.
        if (FMLCommonHandler.instance().getMinecraftServerInstance() != null) network.sendToAll(new ServerSettings(config)); // Its own server's: to the LAN's other players.
        ClientSettings.tell(); // Only a client's config screen changes the config.
    }

    private static void loadConfig() {
        // Upgrade Settings
        String category = "upgrade";
        config.setCategoryComment(category,
                "Extended upgrade effects on Mekanism's machines.\n" +
                        "Changes apply to a machine at its next upgrade change or load.");
        enableExtendedUpgrade = config.getBoolean("EnableExtendedUpgrade", category, true,
                "Extending upgrade effects on Mekanism's machines, with the mechanics below. All upgrades stack up to 64.\n" +
                        "The effect per 8 upgrades is set by general/UpgradeModifier in mekanism.cfg.\n" +
                        "Maximum ThreadUpgrades installed in a large machines is set by multiblock/MAXThreadUpgrade in MekanismMultiblockMachine.cfg.\n" +
                        "Overrides mekce/MAX*Upgrade, MAX*UpgradeSize, EnableUpgradeConfigure and Maximumspeedmultiplierforsomemachines in MekanismCE.cfg.\n" +
                        "Disabled, follow CEu settings. Restart to apply.");
        config.getCategory(category).get("EnableExtendedUpgrade").setRequiresMcRestart(true);
        maxSpeed = config.getInt("MaxSpeed", category, 64, 1, Integer.MAX_VALUE,
                "Maximum SpeedUpgrades installed in a machine.\n" +
                        "Integer.MAX_VALUE is unlimited.");
        maxEnergy = config.getInt("MaxEnergy", category, 64, 1, Integer.MAX_VALUE,
                "Maximum EnergyUpgrades installed in a machine.\n" +
                        "Integer.MAX_VALUE is unlimited.");
        maxGas = config.getInt("MaxGas", category, 64, 1, Integer.MAX_VALUE,
                "Maximum GasUpgrades installed in a machine.\n" +
                        "Integer.MAX_VALUE is unlimited.");
        maxMuffling = config.getInt("MaxMuffling", category, 4, 1, 64,
                "Maximum Muffling Upgrades installed in a machine. 1 to silence machines with one upgrade as in Mekanism 1.21.\n" +
                        "Can also be installed in Digital Miners to reduce block break particles exponentially, at max sending no event for far lighter operation.\n" +
                        "Larger max allows finer control over sound and particles, at most 64 steps due to packet bit width.");

        freeEnergy = config.getInt("FreeEnergy", category, 8, 0, Integer.MAX_VALUE,
                "EnergyUpgrades whose saving effect never decays against SpeedUpgrades.\n" +
                        "8 is Mekanism's own limit, so up to there it works as in Mekanism; beyond it, the effect decays as SustEnergy sets.");
        freeGas = config.getInt("FreeGas", category, 8, 0, Integer.MAX_VALUE,
                "GasUpgrades whose saving effect never decays against SpeedUpgrades.\n" +
                        "8 is Mekanism's own limit, so up to there it works as in Mekanism; beyond it, the effect decays as SustGas sets.");
        sustEnergy = config.getFloat("SustEnergy", category, .5F, 0, 1,
                "How much of EnergyUpgrades' saving effect is sustained against SpeedUpgrades.\n" +
                        "At 1 nothing decays, as in Mekanism, and at 0 it decays fully, as in MekanismTweaks 1.1.\n" +
                        "At 0.5, overcoming SpeedUpgrades needs at least their square in EnergyUpgrades; at 0.25, their cube; and so on.");
        sustGas = config.getFloat("SustGas", category, .5F, 0, 1,
                "How much of GasUpgrades' saving effect is sustained against SpeedUpgrades.\n" +
                        "At 1 nothing decays, as in Mekanism, and at 0 it decays fully, as in MekanismTweaks 1.1.\n" +
                        "At 0.5, overcoming SpeedUpgrades needs at least their square in GasUpgrades; at 0.25, their cube; and so on.");
        avoidExcessiveEnergyBuffer = config.getBoolean("AvoidExcessiveEnergyBuffer", category, true,
                "The capacity effect of EnergyUpgrades decays against SpeedUpgrades like their saving effect to avoid an excessive energy buffer, so SpeedUpgrades can raise or lower the buffer.\n" +
                        "Disabled, the buffer grows bloated with EnergyUpgrades, making the machine an energy black hole.");
        useUnconvertedSecondaryFuel = config.getBoolean("UseUnconvertedSecondaryFuel", category, true,
                "When secondary fuel is insufficient, machines operate using unconverted gas and infuse items or liquid/gas in liquid/gas tanks.\n" +
                        "Disabled, convert as set by general/BulkSlotItemConversion in Mekanism.cfg.");

        maxOperationsDigitalMiner = config.getInt("MaxOperationsDigitalMiner", category, 4096, 1, Integer.MAX_VALUE / 20,
                "Maximum mining operations per Digital Miner per tick.");
        maxOperationsPump = config.getInt("MaxOperationsPump", category, 4096, 1, Integer.MAX_VALUE / 20,
                "Maximum pumping operations per Electric Pump per tick.");
        maxOperationsPlenisher = config.getInt("MaxOperationsPlenisher", category, 4096, 1, Integer.MAX_VALUE / 20,
                "Maximum placement operations per Fluidic Plenisher per tick.");
        maxOperationsFormulaicAssemblicator = config.getInt("MaxOperationsFormulaicAssemblicator", category, 4096, 1, Integer.MAX_VALUE / 20,
                "Maximum crafts per Formulaic Assemblicator per tick.");
        maxOperationsVoidMineralExcavator = config.getInt("MaxOperationsVoidMineralExcavator", category, 4096, 1, Integer.MAX_VALUE / 20,
                "Maximum void ore mining operations per Void Mineral Excavator per tick.");
        maxOperationsRecipe = config.getInt("MaxOperationsRecipe", category, 4096, 1, Integer.MAX_VALUE / 20,
                "Maximum recipe batches per machine per tick, at most slot-limit operations per batch.");
        maxOperationsExpScaled = config.getInt("MaxOperationsExpScaled", category, 4096 * 512, 1, Integer.MAX_VALUE,
                "Maximum operations per exponentially scaling machine (e.g., Electrolytic Separator, Chemical Infuser) per tick.");

        // Enchantment Settings
        category = "enchant";
        config.setCategoryComment(category,
                "Enchantments on Mekanism's equipment, storage and transmitters.\n" +
                        "Changes apply at once.");
        enableMekanismEnchant = config.getBoolean("EnableMekanismEnchant", category, true,
                "Enchanting Mekanism's equipment, storage, transmitters and Robit with respective type-based enchantments and Holding, with the custom handling below.\n" +
                        "Enchantability and BookEnchantable can restrict enchanting methods, while more direct methods such as Thaumcraft's Infusion Enchantment and Botania's Mana Enchanter enchant regardless.\n" +
                        "Disabled, only general type-based enchantments can be applied via anvils and work as in Minecraft. Restart to apply.");
        config.getCategory(category).get("EnableMekanismEnchant").setRequiresMcRestart(true);
        enchantability = config.getInt("Enchantability", category, 40, 0, 100,
                "Enchantability of Mekanism's equipment, storage and transmitters.\n" +
                        "For reference: Refined Obsidian 40, gold 22, Refined Glowstone 18, diamond and steel 10.\n" +
                        "0 to disable enchanting via enchanting tables.");
        bookEnchantable = config.getBoolean("BookEnchantable", category, true,
                "Allow the anvil to apply enchanted books to Mekanism's equipment, storage and transmitters.\n" +
                        "false to prevent enchanting via anvils.");
        allowAxeEnchantPaxel = config.getBoolean("AllowAxeEnchantPaxel", category, true,
                "Allow axe enchantments on Mekanism Tools' Paxels, otherwise inapplicable due to not being ItemAxe.");
        allowSwordEnchantAtomicDisassembler = config.getBoolean("AllowSwordEnchantAtomicDisassembler", category, true,
                "Allow sword enchantments on Atomic Disassembler, except Sweeping Edge.");
        allowSuitableEnchantRobit = config.getBoolean("AllowSuitableEnchantRobit", category, true,
                "Allow armor enchantments and Efficiency on Robit, multiplying walking speed by 1+0.2*efficiency and smelting speed by 2+efficiency^2.");
        allowAdditiveEnchantModularGear = config.getBoolean("AllowAdditiveEnchantModularGear", category, true,
                "Allow enchanting Meka-Tool as Atomic Disassembler and MekaSuit as armor etc., adding to the levels of the modules matching the enchantments.\n" +
                        "Disabled, uses the higher of the enchantment or module level as in Mekanism v10.");

        enableEfficiencyAtomicDisassembler = config.getBoolean("EnableEfficiencyAtomicDisassembler", category, true,
                "Efficiency on Atomic Disassembler and Meka-Tool multiplies each mode's efficiency and maximum blocks mined per tick by 1 + its bonus mining speed, scaling the tool's mining speed and energy usage.\n" +
                        "Each tick uses as much energy as mining the maximum blocks, even if fewer are mined.");
        enableDamageAtomicDisassembler = config.getBoolean("EnableDamageAtomicDisassembler", category, true,
                "Damage enchantments on Atomic Disassembler and Meka-Tool multiply the tool's amplified attack damage by 1 + their bonus damage, scaling the tool's damage and energy usage.\n" +
                        "For balancing, the extra energy usage is the net enchantment level achieving the increased damage by bonus damage alone, converted to the XP needed at an enchanting table, times EnergyPerXP.");
        enableUnbreaking = config.getBoolean("EnableUnbreaking", category, true,
                "Unbreaking saves energy, gas and liquid per use.");
        enableInfinityProjectile = config.getBoolean("EnableInfinityProjectile", category, true,
                "Infinity on Electric Bow and Flamethrower.\n" +
                        "Electric Bow fires without arrows, and Flamethrower without hydrogen.");
        enableInfinityHohlraum = config.getBoolean("EnableInfinityHohlraum", category, false,
                "Infinity on hohlraums, which are then never consumed.\n" +
                        "They ignite reactors even when not full, injecting the fuel they hold.");
        enableMending = config.getBoolean("EnableMending", category, true,
                "Mending recharges energy, gas and fluid from experience.");
        energyPerXp = config.getInt("EnergyPerXP", category, 400, 1, Integer.MAX_VALUE,
                "Joules per XP with Mending (half with Apotheosis's Life Mending) for energy equipment and storages, with Damage Enchantment for Atomic Disassembler and Meka-Tool, and with enchanting modules for modular gear.\n" +
                        "Vanilla Mending repairs 2 durability per XP; 400 is two blocks with Atomic Disassembler in Normal mode.");
        fluidPerXp = config.getInt("FluidPerXP", category, 10, 1, Integer.MAX_VALUE,
                "mB of gas or liquid per XP with Mending (half with Apotheosis's Life Mending) for equipment and storages of gas or liquid.\n" +
                        "Vanilla Mending repairs 2 durability per XP; 10 is ten ticks of Flamethrower, Jetpack or Scuba Tank, and a full Hohlraum.");
        allowMendingEnergyStorage = config.getBoolean("AllowMendingEnergyStorage", category, true,
                "Allow Mending on energy storages like Energy Tablet and Energy Cube, which turns experience into energy.");
        allowMendingFluidStorage = config.getBoolean("AllowMendingFluidStorage", category, false,
                "Allow Mending on fluid storages like Gauge Dropper and Fluid Tank, which turns experience into the gas or liquid inside.");

        enableHolding = config.getBoolean("EnableHolding", category, true,
                "Allow CoFH's Holding on Mekanism's equipment, storage and transmitters.\n" +
                        "Provides 4 pages per level for Personal Chest, Hybrid Storage and Robit, and multiplies item/fluid/gas/energy/heat capacities and transfer rates by 4 per level for equipment, storage blocks and transmitters.\n" +
                        "When disabled or disenchanted, contents beyond the base capacity can be lost.");
        allowHoldingInductionMatrix = config.getBoolean("AllowHoldingInductionMatrix", category, false,
                "Allow Holding on Induction Cell and Induction Provider, multiplying energy capacity or transfer rate.");
        allowHoldingLasers = config.getBoolean("AllowHoldingLasers", category, true,
                "Allow Holding on Laser, Laser Amplifier and Laser Tractor Beam, multiplying energy capacity and beam energy, breaking multiple blocks within a tick while beam energy remains.\n" +
                        "Maximum laser reach is set by general/LaserRange in mekanism.cfg.");
        allowHoldingMultiblockHousing = config.getBoolean("AllowHoldingMultiblockHousing", category, true,
                "Allow Holding on multiblock housing like casing, glass, valve, controller, etc., per average level across the entire housing multiplying fluid/energy/heat capacities except reactor fuel tanks and evaporation output tank, for Dynamic Tank, Thermal Evaporation Plant, Fusion/Naquadah Reactor, Industrial Turbine, Thermoelectric Boiler, Fission Reactor, and Supercritical Phase Shifter.");
        allowHoldingSalinationController = config.getBoolean("AllowHoldingSalinationController", category, true,
                "Allow Holding on Thermal Evaporation Controller, multiplying output tank.");
        allowHoldingReactorController = config.getBoolean("AllowHoldingReactorController", category, true,
                "Allow Holding on Fusion Reactor Controller and Naquadah Reactor Controller, multiplying fuel tanks and maximum configurable injection rate.");
        allowHoldingSteamParts = config.getBoolean("AllowHoldingSteamParts", category, true,
                "Allow Holding on parts of Industrial Turbine and Thermoelectric Boiler, multiplying heat transfer for Superheating Element, steam flow for Turbine Vent and Pressure Disperser, water recovery for Saturating Condenser, harnessed blades for Electromagnetic Coil, and blade length for Turbine Rotor which must fit inside the turbine.");
        allowHoldingFissionFuel = config.getBoolean("AllowHoldingFissionFuel", category, true,
                "Allow Holding on Fission Fuel Assembly and Control Rod Assembly, multiplying waste capacity and burn rate, or maximum configurable burn rate per fuel assembly.");
        allowHoldingSuperchargedCoil = config.getBoolean("AllowHoldingSuperchargedCoil", category, true,
                "Allow Holding on Supercharged Coil, multiplying maximum energy input.");
        enableMultishot = config.getBoolean("EnableMultishot", category, true,
                "Allow CoFH's Multishot on Electric Bow and Flamethrower.\n" +
                        "Flamethrower flames hit through invulnerability only within the Multishot volley, while CoFH Core 1.12.2 lets all shots through.\n" +
                        "For all flames to hit through, enable misc/FlamethrowerIgnoreInvulnerability.");
        enableFlameLevels = config.getBoolean("EnableFlameLevels", category, true,
                "Flame increases burn duration per level, and can be enchanted up to Flame II.\n" +
                        "Electric Bow's fire mode and Flamethrower are each treated as one level higher.\n" +
                        "Flamethrower's range grows by the same multiplier.");

        // Miscellaneous Settings
        category = "misc";
        config.setCategoryComment(category,
                "Miscellaneous additions to Mekanism's equipment and machines.\n" +
                        "Changes apply at once.");
        enableMiscFeatures = config.getBoolean("EnableMiscFeatures", category, true,
                "Adding miscellaneous features to Mekanism's equipment and machines, with the functions below.\n" +
                        "Disabled, everything works as in Mekanism. Restart to apply.");
        config.getCategory(category).get("EnableMiscFeatures").setRequiresMcRestart(true);
        bulkInstallEight = config.getBoolean("BulkInstallEight", category, true,
                "Sneak-right-clicking with upgrades installs 8, as in Mekanism v10, or 1 when disabled, as in Mekanism v9. Configurable on each client.\n" +
                        "Furthermore, hold down to install repeatedly, or double-click to install the whole stack.");
        bulkRemoveEight = config.getBoolean("BulkRemoveEight", category, true,
                "Sneak-left-clicking with upgrades or empty hand removes 8, or 1 when disabled. Configurable on each client.\n" +
                        "Furthermore, double-click to remove all of that upgrade.");
        sanitizeEnergyStorage = config.getBoolean("SanitizeEnergyStorage", category, true,
                "Capacities and charge rates of equipment and storage are multiplied by 1.25 to produce sane values in RF/FE: Ultimate Energy Cube holds 64.0 MRF / 160.0 MJ.\n" +
                        "Disabled, capacities and charge rates are based on Mekanism joules to produce insane values in RF/FE: Ultimate Energy Cube holds 51.2 MRF / 128.0 MJ.");

        unlimitDynamicTank = config.getBoolean("UnlimitDynamicTank", category, true,
                "Relieve Dynamic Tank of the 18-block size limit, scaling capacity with volume.");
        unlimitThermalEvaporationPlant = config.getBoolean("UnlimitThermalEvaporationPlant", category, true,
                "Relieve Thermal Evaporation Plant of the 4x4 base and the 3-18 height limit (down to 3x3x2), scaling input tank and heat capacity with internal volume, and output tank with internal floor area.\n" +
                        "Solar generators work anywhere on surfaces within the plant, and the water level renders up to the leaking height, so solars along the edges (except the corners) lower the water level and internal volume.\n" +
                        "Maximum temperature is set by general/EvaporationMaxTemp in mekanism.cfg.");
        unlimitInductionMatrix = config.getBoolean("UnlimitInductionMatrix", category, true,
                "Relieve Induction Matrix of the 18-block size limit, while also charging and discharging items via GUI up to the output rate and 256 times the item's transfer rate.");
        unlimitIndustrialTurbine = config.getBoolean("UnlimitIndustrialTurbine", category, true,
                "Relieve Industrial Turbine of the 18-block size limit, scaling energy capacity with volume, steam tank with steam volume, steam flow with steam volume times Pressure Dispersers, and blade length with rotor height though larger blades must fit inside turbines, while also blades beyond Electromagnetic Coil harnessing spin freely.\n" +
                        "Note that efficiency is the total share of steam captured across the area each blade sweeps, with full remixing between stages yielding 1 − ∏(1 − (swept area) / (floor area)), reaching 91.0% with 28 blades in 17x17 turbines and 99.96% in 11x11 turbines.\n" +
                        "Disabled, efficiency is (blades)/28, reaching 100% with 28 blades in any shape as in Mekanism.");
        unlimitThermoelectricBoiler = config.getBoolean("UnlimitThermoelectricBoiler", category, true,
                "Relieve Thermoelectric Boiler of the 18-block size limit, scaling water tank with water volume, steam tank with steam volume, and heat capacity with housing blocks.");
        unlimitFissionReactor = config.getBoolean("UnlimitFissionReactor", category, true,
                "Relieve Fission Reactor of the 18-block size limit, scaling coolant tanks with volume, and heat capacity with housing blocks.");
        unlimitFusionReactor = config.getBoolean("UnlimitFusionReactor", category, true,
                "Relieve Fusion Reactor and Naquadah Reactor of shape restrictions to allow any sealed shape forming the plasma to fit the largest inscribed sphere, scaling fuel tanks, maximum configurable injection rate and plasma heat capacity with plasma volume, heat transfer with internal surface area, and water, steam and energy capacities with housing blocks, with also Reactor Controller and Laser Focus Matrix placeable anywhere on the faces in any direction, scaling display gauges with the two-tick average of configured injection rate or actual burn rate.\n" +
                        "Note that plasma heat capacity is 1 J/K by default regardless of ignition state, and extend laser energy conversion rate to decrease with temperature as (1 + 22.5 × (T/10^8)^(3/2))^-1, with 22.5 keeping the laser energy required for ignition equal to 1 GJ.\n" +
                        "Disabled, plasma heat capacity is 10 J/K before ignition and 100 J/K after ignition as in Mekanism.");
        unlimitSPS = config.getBoolean("UnlimitSPS", category, true,
                "Relieve Supercritical Phase Shifter of shape restrictions to allow any sealed shape forming the core to fit the largest inscribed sphere, scaling input tank with core volume, energy input with core volume times adjacent Supercharged Coils, and output tank with housing blocks.");

        flamethrowerIgnoreInvulnerability = config.getBoolean("FlamethrowerIgnoreInvulnerability", category, false,
                "All Flamethrower flames hit through invulnerability.\n" +
                        "Disabled, subject to invulnerability as in Mekanism, except within a Multishot volley.");
        playerActionFlamethrower = config.getBoolean("PlayerActionFlamethrower", category, true,
                "Flamethrower smelts and ignites as its user.\n" +
                        "Disabled, smelts and ignites bypassing protection as in Mekanism.");
        playerActionDigitalMiner = config.getBoolean("PlayerActionDigitalMiner", category, true,
                "Digital Miner mines as its placer.\n" +
                        "Disabled, cannot mine protected blocks as Mekanism's fake player.");
        playerActionAtomicDisassembler = config.getBoolean("PlayerActionAtomicDisassembler", category, true,
                "Atomic Disassembler and Meka-Tool mine veins as their user, with their enchantments.\n" +
                        "Disabled, mine veins except origins bypassing protection and without enchantments as in Mekanism.");
        atomicDisassemblerAdaptive = config.getBoolean("AtomicDisassemblerAdaptive", category, true,
                "When mining a block within a tick or overkilling a mob, Atomic Disassembler and Meka-Tool throttle down to the output needed to insta-mine (at least 1/2 of their efficiency) or kill (at least 1/5 of their max attack damage).\n" +
                        "Disabled, use energy for their full mining power (exceptionally 1/2 for zero-hardness blocks) and attack damage (still dealing 4 damage without energy), as in Mekanism.");
        atomicDisassemblerMidair = config.getBoolean("AtomicDisassemblerMidair", category, true,
                "Atomic Disassembler and Meka-Tool take no mining penalty in midair.\n" +
                        "Disabled, mine 5 times slower in midair and frequently leave ghost blocks when fast mining midair as in Minecraft.");
        atomicDisassemblerNeighborRange = config.getInt("AtomicDisassemblerNeighborRange", category, 2, 0, GabaAna.MAX_NEIGHBOR_RANGE,
                "How far Atomic Disassembler searches for neighboring blocks to form veins.\n" +
                        "1 checks 26 neighbors within \u00b11 block from the current block, 2 checks 124 within \u00b12 blocks, and so on.\n" +
                        "0 checks the 6 faces, as in Mekanism. Always nearest first prioritizing the facing direction.\n" +
                        "The maximum blocks per vein is set by general/DisassemblerMiningCount in mekanism.cfg.");
        atomicDisassemblerMiningRange = config.getInt("AtomicDisassemblerMiningRange", category, 10, 1, Integer.MAX_VALUE,
                "How far from the origin Atomic Disassembler can form veins.\n" +
                        "Incidentally, general/DisassemblerVeinMiningMode in mekanism.cfg now defaults to true and Extended Vein has been restored, so Atomic Disassembler can mine veins in new worlds as in Mekanism 1.12.2 (set to true in existing worlds).");
        atomicDisassemblerUnifiedVeinCalc = config.getBoolean("AtomicDisassemblerUnifiedVeinCalc", category, true,
                "Energy usage of Atomic Disassembler and Meka-Tool for vein-mined blocks scales with the mined count by (1 + (count - 1) / 8)^(2/3) within the mining range, though with no vertical limit to handle trees and towers.\n" +
                        "Disabled, scales with the Chebyshev distance from origins by 1/2 × distance^1.5 for Vein targets or distance^2 otherwise within the mining range, though with no limit for Vein targets to handle trees as in Mekanism 10.\n" +
                        "Either way, energy usage for ±n chains scales by n^2, and for Atomic Disassembler scales by efficiency.");

        enableGabaAna = config.getBoolean("EnableGabaAna", category, true,
                "Enable GabaAna features for Atomic Disassembler and Meka-Tool.\n" +
                        "The degree of GabaAna is controlled by each client, so please disable as desired if too loose.");
        gabaAnaDisassembler = config.getBoolean("GabaAnaDisassembler", category, true,
                "Atomic Disassembler and Meka-Tool form veins by recursively chaining neighboring blocks.\n" +
                        "Vein mode chains ores, logs and resource blocks matching *ore*|*log*|*block* in Ore Dictionary.\n" +
                        "Extended mode additionally chains blocks with matching Ore Dictionary entries of any type, matching drops and full-block status, or matching sounds and hardness between related classes, yet nonetheless isolates veins for blocks with tile entities, unobtainable blocks like farmland and Twilight Forest magic log cores, and special harvests like grass blocks and tall grasses when using Silk Touch/shears.\n" +
                        "Sneaking or Disabled, forms veins only with matching Block, Pick Block and drops. Configurable on each client.");
        gabaAnaVein = config.getBoolean("GabaAnaVein", category, true,
                "Forms veins by partial Ore Dictionary matches of ore|log|block, so oreIron/oreRedstone/denseoreDiamond can be mined together.\n" +
                        "Disabled, forms veins only by exact Ore Dictionary matches to chain identical types. Configurable on each client.");
        gabaAnaExpansion = config.getBoolean("GabaAnaExpansion", category, false,
                "Expands GabaAna in Extended mode to form veins with partial Ore Dictionary matches of any type, matching materials, or matching sounds and map colors of blocks or materials.\n" +
                        "Ignores vein isolation and full-block status, and compares normal drops regardless of Silk Touch/shears.\n" +
                        "For example, sand/salt/gravel, wooden stairs/planks/chests or stone and ores can be mined together. Configurable on each client.");
        gabaAnaDepthFirst = config.getBoolean("GabaAnaDepthFirst", category, true,
                "Atomic Disassembler and Meka-Tool search veins depth-first, expanding upon discovery to produce funny shapes, as in Mekanism v9.\n" +
                        "Disabled, search breadth-first, expanding in discovery order to produce rounded shapes, as in Mekanism v10. Configurable on each client.");
        gabaAnaGather = config.getBoolean("GabaAnaGather", category, true,
                "When mining a vein, Atomic Disassembler combines all items, experience and break particles at the origin.\n" +
                        "Disabled, items, experience and particles appear where each block was broken, as in Mekanism v9. Configurable on each client.");
        gabaAnaParticleLimit = config.getInt("GabaAnaParticleLimit", category, AtomicDisassemblerParticles.DEFAULT_LIMIT, 0, AtomicDisassemblerParticles.MAX_LIMIT,
                "Maximum break particles gathered at the origin per vein.\n" +
                        "0 to skip break particle events regardless of GabaAnaGather. Configurable on each client.");
        mekaToolSelectiveBlasting = config.getBoolean("MekaToolSelectiveBlasting", category, false,
                "Meka-Tool (with Vein Mining off) breaks only the blocks chained to the origin within the Blasting area.\n" +
                        "Disabled, breaks all blocks within the Blasting area as in Mekanism. Configurable on each client.");
        mekaToolSelectiveVeinBlasting = config.getBoolean("MekaToolSelectiveVeinBlasting", category, true,
                "Meka-Tool forms veins only from the blocks chained to the origin within the Blasting area.\n" +
                        "Disabled, forms veins from all blocks within the Blasting area as in Mekanism. Configurable on each client.");
        mekaToolBlastingZeroHardness = config.getBoolean("MekaToolBlastingZeroHardness", category, true,
                "Meka-Tool's Blasting also works on zero hardness blocks.\n" +
                        "Disabled, does not work on zero hardness blocks as in Mekanism. Configurable on each client.");
        mekaToolBlastingTrim = config.getFloat("MekaToolBlastingTrim", category, 0.125F, 0, 0.5F,
                "Mining within 1/8 (normally 2 pixels) of the bounding box edge by default trims the Blasting area to an even size toward that edge.\n" +
                        "0.5 always trims to an even area, and 0 never trims to keep an odd area as in Mekanism. Configurable on each client.");
        GabaAna.setNeighborRange(atomicDisassemblerNeighborRange);
        enableAdditionalBlockTags = config.getBoolean("EnableAdditionalBlockTags", category, true,
                "Adds missing Ore Dictionary entries to vanilla blocks, following existing conventions like cobblestone for mossy cobblestone and block* for obsidian, clay, hardened clay, etc.\n" +
                        "Also extends hardened clay recipes in Mekanism and GregTech CEu to accept all colors.");
        config.getCategory(category).get("EnableAdditionalBlockTags").setRequiresMcRestart(true);

        freeRunnersMitigatedFallDamage = config.getBoolean("FreeRunnersMitigatedFallDamage", category, true,
                "Free Runners and MekaSuit Boots use energy for the actual fall damage: less with Protection enchantments and Resistance, and none with creative flight capability.\n" +
                        "Disabled, use energy for the unmitigated fall damage as in Mekanism.");
        enableIkistep = config.getBoolean("EnableIkistep", category, true,
                "Enable Ikistep features for Free Runners and Hydraulic Propulsion Unit.\n" +
                        "Ikistep's behavior is self-reported by each client, so adjust freely for comfort.");
        ikistepScale = config.getInt("IkistepScale", category, 1919, 0, Integer.MAX_VALUE,
                "Maximum step height multiplier for Free Runners and Hydraulic Propulsion Unit.\n" +
                        "The base step height is step assist plus other mods' extra step height plus extra jump height from Jump Boost. Configurable on each client.");
        ikistepSneaking = config.getBoolean("IkistepSneaking", category, false,
                "Free Runners step up while sneaking, as in Minecraft 1.7.10.\n" +
                        "Disabled, use the vanilla step height while sneaking, as in Minecraft 1.12.2. Configurable on each client.");
        ikistepLowest = config.getBoolean("IkistepLowest", category, true,
                "When several places fit a step up, Ikistep lands at the hill's bottom.\n" +
                        "Disabled, lands on the highest like treetops, as in IkisugiStepUp. Configurable on each client.");
        ikistepMidair = config.getBoolean("IkistepMidair", category, true,
                "Free Runners and Hydraulic Propulsion Unit step up and jump even in midair, kicking off the air and absorbing fall damage.\n" +
                        "Disabled, step up and jump only on ground/landing as in Minecraft. Configurable on each client.");
        ikistepAutoHeight = config.getInt("IkistepAutoHeight", category, 4, 0, Integer.MAX_VALUE,
                "Maximum step height multiplier for automatic Ikistep, counting distance to the ground in midair.\n" +
                        "Further Ikistep up to IkistepScale requires an explicit jump-key press. Configurable on each client.");
        energyUsageIkistep = config.getInt("EnergyUsageIkistep", category, 50, 0, Integer.MAX_VALUE,
                "Energy usage per Ikistep is 50 × fallDamage((stepHeight / baseStepHeight - 1)^2) J as Free Runners use 50 J per fall damage by default.");
        energyUsageMidair = config.getInt("EnergyUsageMidair", category, 5, 0, Integer.MAX_VALUE,
                "Energy usage per air kick is 5 × fallDamage((fallDistance - 3 + stepHeight) / baseStepHeight + 1) J as 1/10 times Free Runners' energy usage of 50 J per fall damage by default.");
        config.local.addAll(Arrays.asList("BulkInstallEight", "BulkRemoveEight", "GabaAnaDisassembler", "GabaAnaVein", "GabaAnaExpansion", "GabaAnaDepthFirst", "GabaAnaGather", "GabaAnaParticleLimit",
                "MekaToolSelectiveBlasting", "MekaToolSelectiveVeinBlasting", "MekaToolBlastingZeroHardness", "MekaToolBlastingTrim", "IkistepScale", "IkistepSneaking", "IkistepLowest", "IkistepMidair", "IkistepAutoHeight")); // Each client's own, which the server does not tell.
        ClientSettings.read(config);

        // Module Settings
        if (MixinPlugin.modules) {
            category = "module";
            config.setCategoryComment(category,
                    "Extended module effects on Mekanism's modular gear.\n" +
                            "Restart to apply.");
            enableExtendedModule = config.getBoolean("EnableExtendedModule", category, true,
                    "Extending module effects on Mekanism's modular gear, with the enhancements below. All modules stack up to 64 and are installed at once.\n" +
                            "Disabled, installable up to the maximum enchantment level for enchanting modules, 8 for energy modules, and 4 or 5 for others as in Mekanism, and mostly up to 10 or 64 for addon modules as in MekanismMoreMekaSuitModules.");
            config.getCategory(category).get("EnableExtendedModule").setRequiresMcRestart(true);
            moduleTweakerTweaks = config.getBoolean("ModuleTweakerTweaks", category, true,
                    "Tweak the Module Tweaker GUI with color-matched selection frames, cropped module icons, adaptive layouts, and remembering the last selected gear/module and scroll positions. Configurable on each client.");
            config.local.add("ModuleTweakerTweaks");
            maxMiningSpeed = moduleLimit("MaxMiningSpeed", 8, 8,
                    "Maximum Excavation Escalation Units installed in Meka-Tool, beyond Extreme's 128 efficiency including Ultimate 256, Overclocked 512, Supreme 1024 and Lunatic 2048 (insta-mining obsidian).\n" +
                            "Energy usage per block scales with efficiency but vein-mined blocks are independent of efficiency unlike Atomic Disassembler as in Mekanism.\n" +
                            "The power can be throttled down by misc/AtomicDisassemblerAdaptive and ghost blocks do not haunt the client with misc/AtomicDisassemblerMidair even not stabilized gyroscopically.");
            maxBlasting = moduleLimit("MaxBlasting", 8, 8,
                    "Maximum Blasting Units installed in Meka-Tool, beyond Extreme's 9×9 including Insane 11×11, Ludicrous 13×13, ZPM 15×15 and Ultimate 17×17 (one chunk when aiming at block corners).\n" +
                            "The area can be trimmed by misc/MekaToolBlastingTrim and chosen by misc/MekaToolSelectiveBlasting and misc/MekaToolSelectiveVeinBlasting. Also grasses can be blasted by misc/MekaToolBlastingZeroHardness.");
            veinSizePerBlasting = config.getInt("VeinSizePerBlasting", category, 1, 0, Integer.MAX_VALUE,
                    "Vein size multiplier per geometric mean of the Blasting dimensions, so larger blasting forms larger veins.\n" +
                            "0 to not depend on Blasting directly yet scale by block types within the Blasting area as in Mekanism.");
            neighborRangePerBlasting = config.getInt("NeighborRangePerBlasting", category, 1, 0, Integer.MAX_VALUE,
                    "Additional neighbor range per Blasting Power, on top of misc/AtomicDisassemblerNeighborRange.\n" +
                            "0 to not depend on Blasting as in Mekanism.");
            maxVein = moduleLimit("MaxVein", 8, Integer.MAX_VALUE,
                    "Maximum Vein Mining Units installed in Meka-Tool, with 2 mining range per unit to form veins up to Chebyshev distance 16 by default.\n" +
                            "Vein behavior can be adjusted by misc/AtomicDisassemblerNeighborRange~GabaAnaParticleLimit.");
            veinSizePerRange = config.getInt("VeinSizePerRange", category, 16, 0, Integer.MAX_VALUE,
                    "Maximum blocks mined per vein per mining range, 128 blocks at range 8 as in Mekanism, 256 blocks at range 16 to mine 4096 blocks when blasting 16x16.\n" +
                            "Thus, MaxVeinSize is (range×VeinSizePerRange)×(blasting×VeinSizePerBlasting)×(block types within the Blasting area). Energy usage per vein-mined block scales by (range/2)×(blasting×VeinSizePerBlasting)×(block types within the Blasting area).\n" +
                            "0 to not depend on range, replacing (range×VeinSizePerRange) with general/DisassemblerMiningCount in mekanism.cfg and (range/2) with 1 as in Mekanism.");
            radialMenuTweaks = config.getBoolean("RadialMenuTweaks", category, true,
                    "Tweak the radial menus of Meka-Tool, Atomic Disassembler and Configurator with color-matched icons for existing modes, custom icons for Vein Mining off and the additional Blasting Power and Excavation Speed modes, and appropriate themed colors. Configurable on each client.");
            config.local.add("RadialMenuTweaks");

            maxMagnet = moduleLimit("MaxMagnet", 8, Integer.MAX_VALUE,
                    "Maximum Magnetic Attraction Units installed in MekaSuit Boots, attracting pickups like items and experience in a second within a range of 2, 4, 8, 16, and 8×floor(units^2/8) beyond 4 units, keeping up with player speed.");
            energyUsageEntityDisplay = config.getInt("EnergyUsageEntityDisplay", category, 250, 0, Integer.MAX_VALUE,
                    "Energy usage per tick of Entity Display Box Unit is 250×range J as per Magnetic Attraction Units by default, with range extended up to 512.");
            maxKillAura = moduleLimit("MaxKillAura", 8, Integer.MAX_VALUE,
                    "Maximum Automatic Attack Units installed in MekaSuit Helmet, with 8×floor(units^2/8) range beyond 4 units, and 10, 5, 0, -1, -2, -3... attack delay beyond 5 units (negative ticks for multiple attacks).\n" +
                            "Targets also include multipart entities like Ender Dragon, entities with health left like Target Dummy as living (but not broken Guardian Crystal) regardless of isEntityAlive, pets as their owners and projectiles as their shooters, while also adding dedicated targeting settings for neutral mobs and other entities.\n" +
                            "In addition, attacks using the held item ignoring invulnerability time, without sweeping or durability loss but with energy usage, while also collecting pickups.");
            energyUsageKillAura = config.getInt("EnergyUsageKillAura", category, 1000, 0, Integer.MAX_VALUE,
                    "Energy usage per attack of Automatic Attack Units is 1000×distance^2×(damage per tick)^2 J as 10×(damage per tick)^2 times Teleportation Unit by default.");
            maxXray = moduleLimit("MaxXray", 8, Integer.MAX_VALUE,
                    "Maximum Ore Visual Enhancement Units installed in MekaSuit Helmet, doubling range per unit with 5s, 1s, 5, 0, -1, -2, -3... scan delay beyond 4 units (negative ticks for multiple Automatic Ore Mining).");
            energyUsageXray = config.getInt("EnergyUsageXray", category, 1000, 0, Integer.MAX_VALUE,
                    "Energy usage per scan of Ore Visual Enhancement Units is 1000×range^2 J as 10 times Teleportation Unit by default.");
            maxImpactWave = moduleLimit("MaxImpactWave", 8, Integer.MAX_VALUE,
                    "Maximum Impact Wave Units installed in MekaSuit Boots, adding 0.20 impact damage per fall distance and 5 impact radius and -5 trigger height per unit, with negative heights added to the fall distance.");
            energyUsageImpactWave = config.getInt("EnergyUsageImpactWave", category, 1000, 0, Integer.MAX_VALUE,
                    "Energy usage per impact of Impact Wave Units is 1000×(impact damage)×(impact radius)^2 J by default.");

            maxAttack = moduleLimit("MaxAttack", 8, Integer.MAX_VALUE,
                    "Maximum Attack Amplification Units installed in Meka-Tool, adding 8 damage per unit.");
            maxFarming = moduleLimit("MaxFarming", 8, Integer.MAX_VALUE,
                    "Maximum Farming Units installed in Meka-Tool, adding 2 farming radius per unit.");
            maxVision = moduleLimit("MaxVision", 8, Integer.MAX_VALUE,
                    "Maximum Vision Enhancement Units installed in MekaSuit Helmet, scaling the fog distance by units^1.25 / 4.");
            maxElectrolytic = moduleLimit("MaxElectrolytic", 8, Integer.MAX_VALUE,
                    "Maximum Electrolytic Breathing Units installed in MekaSuit Helmet, doubling production per unit.");
            maxJetpack = moduleLimit("MaxJetpack", 8, Integer.MAX_VALUE,
                    "Maximum Jetpack Units installed in MekaSuit Bodyarmor, adding 1 thrust multiplier per unit.");
            maxSprint = moduleLimit("MaxSprint", 8, Integer.MAX_VALUE,
                    "Maximum Locomotive Boosting Units installed in MekaSuit Pants, with 0.25 sprint boost per unit beyond 4 units.");
            maxSneaking = moduleLimit("MaxSneaking", 8, Integer.MAX_VALUE,
                    "Maximum Motorized Servo Units installed in MekaSuit Pants, adding +15% sneaking speed multiplier per unit.");
            maxSwim = moduleLimit("MaxSwim", 8, Integer.MAX_VALUE,
                    "Maximum Hydrostatic Repulsor Units installed in MekaSuit Pants, adding 1 swim speed per unit.");
            maxJump = moduleLimit("MaxJump", 8, Integer.MAX_VALUE,
                    "Maximum Hydraulic Propulsion Units installed in MekaSuit Boots, adding 2.0 jump boost and 0.5 step assist per unit.");

            maxFortune = moduleLimit("MaxFortune", 16, Integer.MAX_VALUE,
                    "Maximum Ore Refinement Units installed in Meka-Tool, adding 1 Fortune level per unit.");
            maxLooting = moduleLimit("MaxLooting", 16, Integer.MAX_VALUE,
                    "Maximum Looting Amplification Units installed in Meka-Tool, adding 1 Looting level per unit.");
            maxKnockback = moduleLimit("MaxKnockback", 16, Integer.MAX_VALUE,
                    "Maximum Knockback Control Units installed in Meka-Tool, adding 1 Knockback level per unit.");
            maxFrostWalker = moduleLimit("MaxFrostWalker", 16, Integer.MAX_VALUE,
                    "Maximum Frost Walker Units installed in MekaSuit Boots, adding 1 Frost Walker level per unit.");
            maxLuck = moduleLimit("MaxLuck", 16, Integer.MAX_VALUE,
                    "Maximum Underwater Collection Modules installed in Meka Fishing Rod, adding 1 Luck of the Sea level per unit.");
            maxLure = moduleLimit("MaxLure", 16, Integer.MAX_VALUE,
                    "Maximum Bait Modules installed in Meka Fishing Rod, reducing 100 wait ticks and speeding up casting by +50% per unit.\n" +
                            "When the wait is 0 or less, up to |wait|+1 catches occur per tick depending on cast speed and position.");
            enchantingModuleXPEnergyCalc = config.getBoolean("EnchantingModuleXPEnergyCalc", category, true,
                    "For balancing, the extra energy usage of enchanting modules is the enchantment level emulated, converted to the XP needed at an enchanting table, times enchant/EnergyPerXP, times 2^rarity (as per anvil cost multipliers: Common 1, Uncommon 2, Rare 4, Very Rare 8), times the level.\n" +
                            "Disabled, no energy usage as in Mekanism, or negligible energy usage as in MekanismMoreMekaSuitModules.");

            maxEnergyUnit = moduleLimit("MaxEnergyUnit", 16, Integer.MAX_VALUE,
                    "Maximum Energy Units installed in modular gear, doubling energy capacity per unit.");
            maxSolar = moduleLimit("MaxSolar", 16, Integer.MAX_VALUE,
                    "Maximum Solar Recharging Units installed in MekaSuit Helmet, with 500×units J/t in full sunlight.");
            maxGeothermal = moduleLimit("MaxGeothermal", 16, Integer.MAX_VALUE,
                    "Maximum Geothermal Generator Units installed in MekaSuit Pants, with 10.5×(temperature-300)×units J/t from the highest temperature among fluids, fire (500K), and the Nether (330K).\n" +
                            "Incidentally, default values of Heat Generator in MekanismGenerators.cfg are restored to generate decent energy as in Mekanism 1.21.");
            maxExecution = moduleLimit("MaxExecution", 16, Integer.MAX_VALUE,
                    "Maximum Execution Units installed in Meka-Tool, adding +2% execution threshold per unit.");
            energyUsageExecution = config.getInt("EnergyUsageExecution", category, 10000000, 0, Integer.MAX_VALUE,
                    "Energy usage per kill of Execution Units is 10×(remaining health) MJ as 100 times MekaSuit damage absorption by default.");
            maxCounterattack = moduleLimit("MaxCounterattack", 16, Integer.MAX_VALUE,
                    "Maximum Counterattack Units installed in MekaSuit, reflecting +10% damage per unit.");
            energyUsageCounterattack = config.getInt("EnergyUsageCounterattack", category, 100000, 0, Integer.MAX_VALUE,
                    "Energy usage per reflection of Counterattack Units is 100×(reflected damage) kJ as per MekaSuit damage absorption by default.");
            maxEnergyShield = moduleLimit("MaxEnergyShield", 16, Integer.MAX_VALUE,
                    "Maximum Energy Shield Units installed in MekaSuit, doubling Draconic Evolution's Shield Capacity and Shield Recovery per unit.");

            maxPower = moduleLimit("MaxPower", 64, Integer.MAX_VALUE,
                    "Maximum Power Enhancement Units installed in MekaSuit, adding 1 attack damage and 1 attack speed per unit.");
            energyUsagePower = config.getInt("EnergyUsagePower", category, 1000000, 0, Integer.MAX_VALUE,
                    "Energy usage per hit of Power Enhancement Units is 1000×units kJ as 10 times MekaSuit damage absorption by default.");
            maxHP = moduleLimit("MaxHP", 64, Integer.MAX_VALUE,
                    "Maximum HP Enhancement Units installed in MekaSuit, adding 1 max health per unit.");
            energyUsageHP = config.getInt("EnergyUsageHP", category, 10000, 0, Integer.MAX_VALUE,
                    "Energy usage per tick of HP Enhancement Units is 10×units kJ by default.");
            maxEmergencyRescue = moduleLimit("MaxEmergencyRescue", 64, Integer.MAX_VALUE,
                    "Maximum Emergency Rescue Units installed in MekaSuit Helmet, storing 1 Totem of Undying effect per unit.");
            maxCooling = moduleLimit("MaxCooling", 64, Integer.MAX_VALUE,
                    "Maximum Cooling Unit Boosts installed in MekaSuit Bodyarmor, consuming 1 item cooldown tick per unit (allowing multiple uses within a tick).");
            energyUsageCooling = config.getInt("EnergyUsageCooling", category, 100000, 0, Integer.MAX_VALUE,
                    "Energy usage per tick of Cooling Unit Boosts is 100×(consumed ticks) kJ by default.");
            maxChaosVortex = moduleLimit("MaxChaosVortex", 64, Integer.MAX_VALUE,
                    "Maximum Chaos Vortex Stabilization Units installed in MekaSuit Bodyarmor, preventing 1 chaos crystal implosion per unit.");
            energyUsageChaosVortex = config.getInt("EnergyUsageChaosVortex", category, 300000000, 0, Integer.MAX_VALUE,
                    "Energy usage per stabilization of Chaos Vortex Stabilization Units is 3000×100kJ as chaos vortex's center damage times MekaSuit damage absorption by default.");
            energyUsageHealthRegeneration = config.getInt("EnergyUsageHealthRegeneration", category, 1000000, 0, Integer.MAX_VALUE,
                    "Energy usage per tick of Health Regeneration Units is 1000×(restored health) kJ as 10 times MekaSuit damage absorption by default.");
            maxMultipleCatching = moduleLimit("MaxMultipleCatching", 64, Integer.MAX_VALUE,
                    "Maximum Multiple Catching Modules installed in Meka Fishing Rod, with stack/64×units catches per fishing attempt.");
        }

        // Render Settings
        category = "render";
        config.setCategoryComment(category,
                "Generalized rendering styles across Mekanism versions.\n" +
                        "Changes apply at once.");
        enableRenderTweaks = config.getBoolean("EnableRenderTweaks", category, true,
                "Generalizing rendering styles across Mekanism versions, with the techniques below.\n" +
                        "Disabled, rendered as in each Mekanism version. Restart to apply.");
        config.getCategory(category).get("EnableRenderTweaks").setRequiresMcRestart(true);
        unlitFlame = config.getBoolean("UnlitFlame", category, true,
                "Flamethrower flames without lighting, as in Mekanism 1.7.10.\n" +
                        "Disabled, shaded by facing, as in Mekanism 1.12.2.");
        unlitPlasma = config.getBoolean("UnlitPlasma", category, true,
                "Reactor Plasma without lighting, as in Mekanism 1.7.10.\n" +
                        "Disabled, shaded by facing, as in Mekanism 1.12.2.");
        plasmaSize = config.getFloat("PlasmaSize", category, 1, 0, Float.MAX_VALUE,
                "Size of Reactor Plasma.\n" +
                        "1 is Mekanism's.");
        plasmaTemperatureDependence = config.getFloat("PlasmaTemperatureDependence", category, 1, 0, 1,
                "Temperature dependence of Reactor Plasma's turning and pulsing speeds, as in Mekanism 1.7.10.\n" +
                        "0 to disable temperature dependence, as in Mekanism 1.20.1.");
        plasmaPulse = config.getFloat("PlasmaPulse", category, 1, 0, Float.MAX_VALUE,
                "Speed of Reactor Plasma's pulsing, as in Mekanism 1.7.10.\n" +
                        "0 to disable pulsing, as in Mekanism 1.20.1.");
        plasmaRotation = config.getFloat("PlasmaRotation", category, 1, 0, Float.MAX_VALUE,
                "Speed of Reactor Plasma's turning.\n" +
                        "1 is Mekanism's.");

        glintVanillaItemSpeed = config.getFloat("GlintVanillaItemSpeed", category, 1, 0, Float.MAX_VALUE,
                "Speed of the purplish vanilla glint texture on enchanted items.\n" +
                        "1 is vanilla's.");
        glintVanillaItemScale = config.getFloat("GlintVanillaItemScale", category, 1, 0, Float.MAX_VALUE,
                "Tiling scale of the purplish vanilla glint texture on enchanted items.\n" +
                        "1 is vanilla's.");
        glintVanillaArmorSpeed = config.getFloat("GlintVanillaArmorSpeed", category, 1, 0, Float.MAX_VALUE,
                "Speed of the purplish vanilla glint texture on enchanted armor.\n" +
                        "1 is vanilla's.");
        glintVanillaArmorScale = config.getFloat("GlintVanillaArmorScale", category, 1, 0, Float.MAX_VALUE,
                "Tiling scale of the purplish vanilla glint texture on enchanted armor.\n" +
                        "1 is vanilla's.");
        glintMekanismGlintTexture = config.getBoolean("GlintMekanismGlintTexture", category, true,
                "The purplish vanilla glint texture on Mekanism's 3D models, as on vanilla armor.");
        glintMekanismGlintTextureSpeed = config.getFloat("GlintMekanismGlintTextureSpeed", category, 1, 0, Float.MAX_VALUE,
                "Speed of GlintMekanismGlintTexture.\n" +
                        "1 is vanilla armor's.");
        glintMekanismGlintTextureScale = config.getFloat("GlintMekanismGlintTextureScale", category, 2F / 3, 0, Float.MAX_VALUE,
                "Tiling scale of GlintMekanismGlintTexture.\n" +
                        "2/3 is twice vanilla armor's, as most of Mekanism's models are twice as large.");
        glintMekanismOwnTexture = config.getBoolean("GlintMekanismOwnTexture", category, true,
                "The model's own texture flowing as a glint on Mekanism's 3D models.\n" +
                        "With GlintMekanismOwnTexturePurple, as on Mekanism's 3D armor in vanilla Mekanism.");
        glintMekanismOwnTextureGlint = config.getBoolean("GlintMekanismOwnTextureGlint", category, true,
                "The model's own texture times the raw monochrome vanilla glint texture flowing as a glint never too bright.");
        glintMekanismOwnTexturePurple = config.getBoolean("GlintMekanismOwnTexturePurple", category, false,
                "The model's own texture times purple flowing as a glint not too bright.\n" +
                        "Parts drawn after translucent ones, such as Armored Jetpack's chestplate, stay too bright.");
        glintMekanismOwnTextureSpeed = config.getFloat("GlintMekanismOwnTextureSpeed", category, 1, 0, Float.MAX_VALUE,
                "Speed of GlintMekanismOwnTexture.\n" +
                        "1 is vanilla armor's and Mekanism's.");
        glintMekanismOwnTextureScale = config.getFloat("GlintMekanismOwnTextureScale", category, 1F / 3, 0, Float.MAX_VALUE,
                "Tiling scale of GlintMekanismOwnTexture.\n" +
                        "1/3 is Mekanism's, which keeps vanilla armor's though most of its models are twice as large.");
        glintVanillaOwnTexture = config.getBoolean("GlintVanillaOwnTexture", category, false,
                "GlintMekanismOwnTexture also on enchanted items and armor other than Mekanism's 3D models.\n" +
                        "Only while GlintMekanismOwnTexture is enabled.") && glintMekanismOwnTexture;
        glintVanillaOwnTextureItemSpeed = config.getFloat("GlintVanillaOwnTextureItemSpeed", category, 1, 0, Float.MAX_VALUE,
                "Speed of GlintVanillaOwnTexture on enchanted items.\n" +
                        "1 is vanilla's.");
        glintVanillaOwnTextureItemScale = config.getFloat("GlintVanillaOwnTextureItemScale", category, 2, 0, Float.MAX_VALUE,
                "Tiling scale of GlintVanillaOwnTexture on enchanted items.\n" +
                        "1 matches the vanilla glint texture; 4 matches its resolution on 16x16 icons.");
        glintVanillaOwnTextureArmorSpeed = config.getFloat("GlintVanillaOwnTextureArmorSpeed", category, 1, 0, Float.MAX_VALUE,
                "Speed of GlintVanillaOwnTexture on enchanted armor.\n" +
                        "1 is vanilla's.");
        glintVanillaOwnTextureArmorScale = config.getFloat("GlintVanillaOwnTextureArmorScale", category, 2, 0, Float.MAX_VALUE,
                "Tiling scale of GlintVanillaOwnTexture on enchanted armor.\n" +
                        "1 is vanilla armor's, matching the glint texture's resolution on 64x32 armor textures.");

        config.orderAsRead();
        config.save(); // Also when only the order or descriptions changed, which hasChanged misses.
    }

    /**
     * Network
     */
    public static SimpleNetworkWrapper network;

    private static int moduleLimit(String key, int count, int maximum, String description) {
        count = config.getInt(key, "module", count, 1, maximum, description);
        config.getCategory("module").get(key).setRequiresMcRestart(true);
        return count;
    }

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        if (event.getSide().isClient()) MekanismTextureTweaks.register();
        if (enableMiscFeatures && enableAdditionalBlockTags) AdditionalBlockTags.register();
        network = NetworkRegistry.INSTANCE.newSimpleChannel("mekanismtweaks");
        int id = 0;
        network.registerMessage(PickBlockMessage.Handler.class, PickBlockMessage.class, id++, Side.SERVER);
        network.registerMessage(Ikistep.StepMessage.class, Ikistep.StepMessage.class, id++, Side.SERVER);
        network.registerMessage(Ikistep.AirJumpMessage.class, Ikistep.AirJumpMessage.class, id++, Side.SERVER);
        network.registerMessage(Ikistep.AirKickParticles.class, Ikistep.AirKickParticles.class, id++, Side.CLIENT);
        network.registerMessage(ServerSettings.class, ServerSettings.class, id++, Side.CLIENT);
        network.registerMessage(Bulk.Message.class, Bulk.Message.class, id++, Side.SERVER);
        network.registerMessage(ClientSettings.class, ClientSettings.class, id++, Side.SERVER);
        network.registerMessage(AtomicDisassemblerContinuousMining.Message.class, AtomicDisassemblerContinuousMining.Message.class, id++, Side.SERVER);
        network.registerMessage(MiningEffects.Particles.Handler.class, MiningEffects.Particles.class, id++, Side.CLIENT);
        network.registerMessage(Magnet.Pulled.class, Magnet.Pulled.class, id++, Side.CLIENT);
        network.registerMessage(Lightning.Message.Handler.class, Lightning.Message.class, id++, Side.CLIENT);
        if (Loader.isModLoaded("moremekasuitmodules")) {
            network.registerMessage(OreVisualScan.Message.Handler.class, OreVisualScan.Message.class, id++, Side.CLIENT);
            network.registerMessage(OreVisualScan.Mined.Handler.class, OreVisualScan.Mined.class, id++, Side.CLIENT);
        }
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        if (enableMiscFeatures && enableAdditionalBlockTags) AdditionalBlockTags.extendRecipes();
    }

    @SubscribeEvent
    public static void sendServerSettings(PlayerEvent.PlayerLoggedInEvent event) {
        network.sendTo(new ServerSettings(config), (EntityPlayerMP) event.player);
    }

    @SubscribeEvent
    public static void forgetServerSettings(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        ServerSettings.forget();
        loadConfig();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void moveMagnet(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) Magnet.tick(event.player); // After Mekanism has pulled in its own.
    }

    /**
     * CoreMod
     */
    @Override
    public String[] getASMTransformerClass() {
        return new String[0];
    }

    @Override
    public List<String> getMixinConfigs() {
        // MoreMekaSuitModules 1.3.0 ships its early config but omits the loader from the jar manifest.
        String config = "mixins.moremekasuitmodules.json";
        return getClass().getClassLoader().getResource(config) == null ? Collections.emptyList() : Collections.singletonList(config);
    }

    @Override
    public String getModContainerClass() {
        return null;
    }

    @Nullable
    @Override
    public String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> map) {
    }

    @Override
    public String getAccessTransformerClass() {
        return null;
    }

}
