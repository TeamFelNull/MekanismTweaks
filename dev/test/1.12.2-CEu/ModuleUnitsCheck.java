// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.api.gear.ModuleData;
import mekanism.api.gear.config.ModuleEnumData;
import mekanism.common.MekanismModules;
import mekanism.common.content.gear.Module;
import mekanism.common.content.gear.ModuleConfigItem;
import mekanism.common.content.gear.mekasuit.ModuleLocomotiveBoostingUnit;
import mekanism.common.item.ItemMekaTool;
import mekanism.common.item.armor.ItemMekaSuitBodyArmor;
import mekanism.common.item.armor.ItemMekaSuitBoots;
import mekanism.common.item.armor.ItemMekaSuitHelmet;
import mekanism.common.item.armor.ItemMekaSuitPants;
import moremekasuitmodules.common.MekaSuitMoreModules;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ModuleOreVisualEnhancementUnit.ScanDelay;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.gmut.VerticalSpeed;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Each module has as many stages as its limit allows units. */
public class ModuleUnitsCheck extends Machines {

    private static final int[] UNITS = {8, 20, 100};
    private static final int MOST = 100;

    public static void main(String[] args) throws Exception {
        setUp();
        MekanismTweaks.maxAttack = MekanismTweaks.maxVein = MekanismTweaks.maxJetpack = MekanismTweaks.maxSprint = MekanismTweaks.maxJump
                = MekanismTweaks.maxKillAura = MekanismTweaks.maxXray = MekanismTweaks.maxImpactWave = MOST;
        check(new ItemMekaTool(), MekanismModules.ATTACK_AMPLIFICATION_UNIT, "getDamage", 64, 160, 800);
        check(new ItemMekaTool(), MekanismModules.VEIN_MINING_UNIT, "getExcavationRange", 16, 40, 200);
        check(new ItemMekaSuitBodyArmor(), MekanismModules.JETPACK_UNIT, "getThrustMultiplier", 8, 20, 100);
        check(new ItemMekaSuitPants(), MekanismModules.LOCOMOTIVE_BOOSTING_UNIT, "getBoost", 1.5, 4.5, 24.5);
        check(new ItemMekaSuitBoots(), MekanismModules.HYDRAULIC_PROPULSION_UNIT, "getBoost", 13, 37, 197);
        check(new ItemMekaSuitBoots(), MekanismModules.HYDRAULIC_PROPULSION_UNIT, "getStepHeight", 4, 10, 50);
        check(new ItemMekaSuitHelmet(), MekaSuitMoreModules.AUTOMATIC_ATTACK_UNIT, "getRange", 64, 400, 1024);
        check(new ItemMekaSuitHelmet(), MekaSuitMoreModules.AUTOMATIC_ATTACK_UNIT, "getTick", 0, -12, -92);
        check(new ItemMekaSuitHelmet(), MekaSuitMoreModules.ORE_VISUAL_ENHANCEMENT_UNIT, "getRange", 512, 1 << 21, Integer.MAX_VALUE);
        check(new ItemMekaSuitHelmet(), MekaSuitMoreModules.ORE_VISUAL_ENHANCEMENT_UNIT, "getScanDelayTicks", 1, 1, 1);
        check(new ItemMekaSuitHelmet(), MekaSuitMoreModules.ORE_VISUAL_ENHANCEMENT_UNIT, "nin$miningPerScan", 1, 13, 93);
        checkScanDelays(4, "60s", "45s", "30s", "15s");
        checkScanDelays(8, "60s", "45s", "30s", "15s", "5s", "1s", "5", "0");
        checkScanDelays(10, "60s", "45s", "30s", "15s", "5s", "1s", "5", "0", "-1", "-2");
        check(new ItemMekaSuitBoots(), MekaSuitMoreModules.IMPACT_WAVE_UNIT, "getTriggerHeight", -15, -75, -475);
        check(new ItemMekaSuitBoots(), MekaSuitMoreModules.IMPACT_WAVE_UNIT, "getRadius", 40, 100, 500);
        check(new ItemMekaSuitBoots(), MekaSuitMoreModules.IMPACT_WAVE_UNIT, "getDamageMultiplier", 1.85F, 4.25F, 20.25F);
        checkSprintScroll();
        VerticalSpeed[] speeds = VerticalSpeed.values();
        check("Vertical speeds go on to " + speeds[MOST].getTextComponent().getUnformattedText(), speeds.length == MOST + 1 && speeds[4].getSpeed() == 3 && speeds[8].getSpeed() == 5 && speeds[0].byIndex(MOST) == speeds[MOST]);
        System.exit(fails == 0 ? 0 : 1);
    }

    private static void checkScanDelays(int most, String... expected) {
        MekanismTweaks.maxXray = most;
        String[] labels = new String[most];
        for (int units = 1; units <= most; units++) labels[units - 1] = ScanDelay.values()[units].getTextComponent().getUnformattedText();
        check("Scan delays up to " + most + " units are " + Arrays.toString(labels), Arrays.equals(labels, expected));
    }

    /** Scrolls from the first mode through all of them and back. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void checkSprintScroll() {
        ItemStack stack = new ItemStack(new ItemMekaSuitPants());
        Module<ModuleLocomotiveBoostingUnit> module = new Module(MekanismModules.LOCOMOTIVE_BOOSTING_UNIT, stack);
        module.setInstalledCount(MOST);
        module.init();
        Set<Float> boosts = new HashSet<>();
        for (int i = 0; i <= MOST; i++) {
            module.getCustomInstance().changeMode(module, null, stack, 1, false);
            boosts.add(module.getCustomInstance().getBoost());
        }
        check("Scrolling goes through all the " + (MOST + 1) + " sprint boosts", boosts.size() == MOST + 1);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void check(Item item, ModuleData<?> type, String getter, double... expected) throws Exception {
        for (int i = 0; i < UNITS.length; i++) {
            Module<?> module = new Module(type, new ItemStack(item));
            module.setInstalledCount(UNITS[i]);
            module.init();
            for (ModuleConfigItem<?> setting : module.getConfigItems()) if (setting.getData() instanceof ModuleEnumData) {
                List<Enum<?>> choices = (List) ((ModuleEnumData) setting.getData()).getEnums();
                ((ModuleEnumData) setting.getData()).set(choices.get(choices.size() - 1));
            }
            Method method = null;
            for (Method candidate : module.getCustomInstance().getClass().getDeclaredMethods()) if (candidate.getName().equals(getter) && candidate.getParameterCount() == 0) method = candidate;
            method.setAccessible(true);
            double value = ((Number) method.invoke(module.getCustomInstance())).doubleValue();
            check(type.getName() + " " + getter + " with " + UNITS[i] + " units is " + value, Math.abs(value - expected[i]) <= Math.abs(expected[i]) * 1e-6);
        }
    }

}
