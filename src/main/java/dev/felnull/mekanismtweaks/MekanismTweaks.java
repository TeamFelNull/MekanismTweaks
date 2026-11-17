package dev.felnull.mekanismtweaks;

import net.minecraft.launchwrapper.Launch;
import net.minecraftforge.fml.client.event.ConfigChangedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;

import javax.annotation.Nullable;
import java.io.File;
import java.util.Map;

@Mod(modid = "mekanismtweaks", dependencies = "required-after:mixinbooter;required-before:mekanism", guiFactory = "dev.felnull.mekanismtweaks.ConfigGuiFactory")
@Mod.EventBusSubscriber
@IFMLLoadingPlugin.Name("mekanismtweaks")
public class MekanismTweaks implements IFMLLoadingPlugin {

    /**
     * Config
     */
    public static boolean enableExtendedUpgrade;
    public static int maxSpeed;
    public static int maxEnergy;
    public static int maxGas;
    public static int maxMuffling;
    public static boolean avoidExcessiveEnergyBuffer;
    public static int freeEnergy;
    public static int freeGas;
    public static float sustEnergy;
    public static float sustGas;
    public static int maxOperationsDigitalMiner;
    public static int maxOperationsPump;
    public static int maxOperationsPlenisher;
    public static int maxOperationsFormulaicAssemblicator;
    public static int maxOperationsFactory;
    public static int maxOperationsOther;
    public static boolean enableMekanismEnchant;
    public static int enchantability;
    public static boolean enableUnbreaking;
    public static boolean enableInfinity;
    public static boolean enableMending;
    public static int mendingEnergy;
    public static int mendingGas;
    public static boolean enableMendingEnergyTablet;
    public static boolean enableMendingGaugeDropper;
    public static boolean enableHolding;
    public static boolean enableMultishot;
    public static boolean enableFlameLevels;
    public static boolean flamethrowerIgnoreInvulnerability;
    public static boolean unlitFlame;
    public static boolean unlitFusionPlasma;
    public static float fusionPlasmaSpeed;
    public static float fusionPlasmaPulse;
    public static float fusionPlasmaRotation;
    public static float glintVanillaSpeed;
    public static float glintVanillaArmorScale;
    public static float glintVanillaItemScale;
    public static float glintMekanismArmorScale;
    public static boolean glintMekanismItemFlow;
    public static float glintMekanismItemFlowSpeed;
    public static float glintMekanismItemFlowScale;

    public static final OrderedConfiguration config = new OrderedConfiguration(new File(Launch.minecraftHome, "config/mekanismtweaks.cfg"));

    static {
        loadConfig(); // Before the mixin plugin reads enableExtendedUpgrade and enableMekanismEnchant.
    }

    @SubscribeEvent
    public static void reloadConfig(ConfigChangedEvent.OnConfigChangedEvent event) {
        if (event.getModID().equals("mekanismtweaks")) loadConfig();
    }

    private static void loadConfig() {
        String category = "upgrade";
        config.setCategoryComment(category,
                "The effect per 8 upgrades is UpgradeModifier in mekanism.cfg.\n" +
                        "Changes apply to a machine when its upgrades change or it is loaded again.");
        enableExtendedUpgrade = config.getBoolean("EnableExtendedUpgrade", category, true,
                "MekanismTweaks' changes to upgrades and machines.\n" +
                        "Disabled, they work as in Mekanism. Restart to apply.");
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
                "Maximum MufflingUpgrades installed in a machine.\n" +
                        "More upgrades reduce sound and particles in finer steps. At most 64, as the count is sent with the block-break effect.");

        avoidExcessiveEnergyBuffer = config.getBoolean("AvoidExcessiveEnergyBuffer", category, true,
                "Avoid an excessive energy buffer.\n" +
                        "The capacity effect of EnergyUpgrades decays against SpeedUpgrades like their saving effect.");
        freeEnergy = config.getInt("FreeEnergy", category, 8, 0, Integer.MAX_VALUE,
                "EnergyUpgrades whose saving effect never decays against SpeedUpgrades.\n" +
                        "8 is Mekanism's own limit, so up to there it works as in Mekanism; beyond it, the effect decays as SustEnergy sets.");
        freeGas = config.getInt("FreeGas", category, 8, 0, Integer.MAX_VALUE,
                "GasUpgrades whose saving effect never decays against SpeedUpgrades.\n" +
                        "8 is Mekanism's own limit, so up to there it works as in Mekanism; beyond it, the effect decays as SustGas sets.");
        sustEnergy = config.getFloat("SustEnergy", category, .5F, 0, 1,
                "How much of the EnergyUpgrades' saving effect is sustained against SpeedUpgrades.\n" +
                        "At 1 nothing decays, as in Mekanism, and at 0 it decays fully, as in MekanismTweaks 1.1.\n" +
                        "At 0.5, overcoming the SpeedUpgrades needs at least their square in EnergyUpgrades; at 0.25, their cube; and so on.");
        sustGas = config.getFloat("SustGas", category, .5F, 0, 1,
                "How much of the GasUpgrades' saving effect is sustained against SpeedUpgrades.\n" +
                        "At 1 nothing decays, as in Mekanism, and at 0 it decays fully, as in MekanismTweaks 1.1.\n" +
                        "At 0.5, overcoming the SpeedUpgrades needs at least their square in GasUpgrades; at 0.25, their cube; and so on.");

        maxOperationsDigitalMiner = config.getInt("MaxOperationsDigitalMiner", category, 32768, 1, Integer.MAX_VALUE / 20,
                "Maximum mining operations per Digital Miner per tick.");
        maxOperationsPump = config.getInt("MaxOperationsPump", category, 32768, 1, Integer.MAX_VALUE / 20,
                "Maximum pumping operations per Electric Pump per tick.");
        maxOperationsPlenisher = config.getInt("MaxOperationsPlenisher", category, 32768, 1, Integer.MAX_VALUE / 20,
                "Maximum placement operations per Fluidic Plenisher per tick.");
        maxOperationsFormulaicAssemblicator = config.getInt("MaxOperationsFormulaicAssemblicator", category, 32768, 1, Integer.MAX_VALUE / 20,
                "Maximum crafts per Formulaic Assemblicator per tick.");
        maxOperationsFactory = config.getInt("MaxOperationsFactory", category, 32768, 1, Integer.MAX_VALUE / 20,
                "Maximum operations per Factory lane per tick.");
        maxOperationsOther = config.getInt("MaxOperationsOther", category, 32768, 1, Integer.MAX_VALUE / 20,
                "Maximum operations per other supported machine per tick.");

        category = "enchant";
        config.setCategoryComment(category,
                "Enchantments on Mekanism's equipment and storage.\n" +
                        "Changes apply at once.");
        enableMekanismEnchant = config.getBoolean("EnableMekanismEnchant", category, true,
                "Enchanting Mekanism's equipment and storage, with the enchantment effects below.\n" +
                        "Disabled, enchantments do nothing on them. Restart to apply.");
        config.getCategory(category).get("EnableMekanismEnchant").setRequiresMcRestart(true);
        enchantability = config.getInt("Enchantability", category, 40, 1, 100,
                "Enchantability of Mekanism's equipment.\n" +
                        "For reference: Refined Obsidian 40, gold 22, Refined Glowstone 18, diamond and steel 10.");

        enableUnbreaking = config.getBoolean("EnableUnbreaking", category, true,
                "Unbreaking saves energy and gas per use.");
        enableInfinity = config.getBoolean("EnableInfinity", category, true,
                "Infinity on the Electric Bow, the Flamethrower and the Hohlraum.\n" +
                        "The Electric Bow fires without arrows, the Flamethrower without hydrogen, and the Hohlraum is never used up.");
        enableMending = config.getBoolean("EnableMending", category, true,
                "Mending recharges energy, gas and fluid from experience.");
        mendingEnergy = config.getInt("MendingEnergy", category, 400, 1, Integer.MAX_VALUE,
                "Joules per XP with Mending, for energy equipment and the Energy Tablet.\n" +
                        "Vanilla Mending repairs 2 durability per XP; 400 is two blocks with the Atomic Disassembler in Normal mode.");
        mendingGas = config.getInt("MendingGas", category, 2, 1, Integer.MAX_VALUE,
                "mB of gas or fluid per XP with Mending, for gas equipment, the Hohlraum (D-T fuel, even when empty) and the Gauge Dropper (adding to what is inside).\n" +
                        "Vanilla Mending repairs 2 durability per XP; 2 is two ticks of the Flamethrower, Jetpack or Scuba Tank.");
        enableMendingEnergyTablet = config.getBoolean("EnableMendingEnergyTablet", category, true,
                "Allow Mending on the Energy Tablet, which turns experience into energy.");
        enableMendingGaugeDropper = config.getBoolean("EnableMendingGaugeDropper", category, false,
                "Allow Mending on the Gauge Dropper, which turns experience into the gas or fluid inside.");
        enableHolding = config.getBoolean("EnableHolding", category, true,
                "Allow CoFH Core's Holding on Mekanism's equipment and storage.\n" +
                        "Holding already applied keeps working when disabled.");
        enableMultishot = config.getBoolean("EnableMultishot", category, true,
                "Allow CoFH Core's Multishot on the Electric Bow and the Flamethrower.\n" +
                        "Flamethrower flames fired together hit through each other's invulnerability, as CoFH Core does for arrows.");
        enableFlameLevels = config.getBoolean("EnableFlameLevels", category, true,
                "Flame increases burn duration per level, and can be enchanted up to Flame II.\n" +
                        "The Electric Bow's fire mode and the Flamethrower are each treated as one level higher.\n" +
                        "The Flamethrower's range grows by the same multiplier.");
        flamethrowerIgnoreInvulnerability = config.getBoolean("FlamethrowerIgnoreInvulnerability", category, false,
                "Every Flamethrower flame hits through the target's invulnerability.\n" +
                        "Disabled, flames respect it as in Mekanism, except those fired together by Multishot.");

        category = "client";
        config.setCategoryComment(category,
                "Rendering on this client.\n" +
                        "Changes apply at once.");
        unlitFlame = config.getBoolean("UnlitFlame", category, true,
                "Draw Flamethrower flames without lighting, so they glow evenly.\n" +
                        "When disabled, they are shaded by their facing.");
        unlitFusionPlasma = config.getBoolean("UnlitFusionPlasma", category, false,
                "Draw the fusion reactor plasma without lighting, as in older Mekanism.\n" +
                        "When disabled, its faces are shaded as in Mekanism 9.");
        fusionPlasmaSpeed = config.getFloat("FusionPlasmaSpeed", category, 1, 0, Float.MAX_VALUE,
                "How fast the fusion reactor plasma turns and pulses.\n" +
                        "At 1 it moves as in Mekanism, faster at hotter plasma; 0 stops it.");
        fusionPlasmaPulse = config.getFloat("FusionPlasmaPulse", category, 1, 0, Float.MAX_VALUE,
                "How much the fusion reactor plasma swells and shrinks.\n" +
                        "At 1 it pulses as in Mekanism; 0 keeps its size. Above about 1.1, a part shrinks past nothing and turns inside out.");
        fusionPlasmaRotation = config.getFloat("FusionPlasmaRotation", category, 1, 0, Float.MAX_VALUE,
                "How fast the fusion reactor plasma turns, besides FusionPlasmaSpeed.\n" +
                        "At 1 it turns as in Mekanism; 0 stops turning but keeps pulsing.");
        glintVanillaSpeed = config.getFloat("GlintVanillaSpeed", category, 1, 0, Float.MAX_VALUE,
                "Multiplies how fast the glint flows on all items and worn equipment, except Mekanism's 3D items with GlintMekanismItemFlow.\n" +
                        "0 stops it.");
        glintVanillaArmorScale = config.getFloat("GlintVanillaArmorScale", category, 1, 0, Float.MAX_VALUE,
                "Multiplies how finely the glint flows on worn armor other than Mekanism's, such as vanilla armor and Elytra.\n" +
                        "It multiplies the current value, which other mods may have changed too; larger is finer.");
        glintVanillaItemScale = config.getFloat("GlintVanillaItemScale", category, 1, 0, Float.MAX_VALUE,
                "Multiplies how finely the glint flows on items drawn as vanilla does, including Mekanism's flat items.\n" +
                        "It multiplies the current value, which other mods may have changed too; larger is finer.");
        glintMekanismArmorScale = config.getFloat("GlintMekanismArmorScale", category, 2, 0, Float.MAX_VALUE,
                "Multiplies how finely the enchantment glint flows on Mekanism's worn equipment, and on its 3D items such as held equipment, Energy Cubes and Fluid Tanks.\n" +
                        "Larger is finer. At 2 they look like vanilla armor, as most of Mekanism's textures are twice as large. The 3D items flow as armor, as they also use a texture of their own.");
        glintMekanismItemFlow = config.getBoolean("GlintMekanismItemFlow", category, false,
                "Flow the glint on Mekanism's 3D items as on vanilla items instead of as on armor.\n" +
                        "Vanilla items flow for a small part of the texture atlas, so on Mekanism's own textures this is fine and slow.");
        glintMekanismItemFlowSpeed = config.getFloat("GlintMekanismItemFlowSpeed", category, 1, 0, Float.MAX_VALUE,
                "How fast the glint flows on Mekanism's 3D items with GlintMekanismItemFlow.\n" +
                        "At 1 it moves over the texture as on vanilla items; 0 stops it.");
        glintMekanismItemFlowScale = config.getFloat("GlintMekanismItemFlowScale", category, 8, 0, Float.MAX_VALUE,
                "How finely the glint flows on Mekanism's 3D items with GlintMekanismItemFlow.\n" +
                        "Larger is finer. Vanilla items use 8, but on the shared texture atlas, so theirs look coarser.");

        config.orderAsRead();
        config.save(); // Also when only the order or descriptions changed, which hasChanged misses.
    }

    /**
     * CoreMod
     */
    @Override
    public String[] getASMTransformerClass() {
        return new String[0];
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
