// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.LevelExperience;
import mekanism.api.energy.IEnergyContainer;
import mekanism.api.gear.ModuleData;
import mekanism.api.gear.config.ModuleEnumData;
import mekanism.common.content.gear.Module;
import mekanism.common.content.gear.ModuleConfigItem;
import mekanism.common.content.gear.ModuleHelper;
import mekanism.common.item.ItemMekaTool;
import mekanism.common.util.StorageUtils;
import moremekasuitmodules.common.MekaSuitMoreModules;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ImpactWaveHandler;
import moremekasuitmodules.common.content.gear.mekanism.mekatool.MekaToolCombatHandler;
import moremekasuitmodules.common.content.gear.mekanism.mekatool.MekaToolSmeltingHandler;
import net.minecraft.entity.monster.EntityWitherSkeleton;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EntityDamageSource;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.event.entity.living.LootingLevelEvent;
import net.minecraftforge.event.entity.player.PlayerFlyableFallEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.lang.reflect.Method;
import java.util.List;

/** The Meka-Tool's MoreMekaSuitModules pay their energy and take effect in survival, and the Impact Wave hears of the falls of players who can fly. */
public class MoreModulesCheck extends Gear {

    private static ItemMekaTool tool;
    private static ItemStack held;

    public static void main(String[] args) throws Exception {
        setUp();
        tool = new ItemMekaTool();
        Survivor player = (Survivor) unsafe.allocateInstance(Survivor.class);
        Victim target = (Victim) unsafe.allocateInstance(Victim.class);
        target.alive = true;
        MekaToolCombatHandler combat = new MekaToolCombatHandler();

        for (boolean calculated : new boolean[]{true, false}) {
            MekanismTweaks.enchantingModuleXPEnergyCalc = calculated;
            hold(MekaSuitMoreModules.LOOTING_AMPLIFICATION_UNIT, 3);
            double before = energy(), expected = calculated ? 3 * 4 * 400 * 1758 : 1500; // Level 33 at the table.
            LootingLevelEvent looting = new LootingLevelEvent(target, new EntityDamageSource("player", player), 3);
            combat.onLootingLevel(looting);
            check("3 Looting Amplification Units add 3 levels for " + expected + " J (" + looting.getLootingLevel() + ", " + (before - energy()) + ")", looting.getLootingLevel() == 6 && before - energy() == expected);
            StorageUtils.getEnergyContainer(held, 0).setEnergy(expected - 100);
            looting = new LootingLevelEvent(target, new EntityDamageSource("player", player), 3);
            combat.onLootingLevel(looting);
            check("Without the energy they add none and take none", looting.getLootingLevel() == 3 && energy() == expected - 100);

            hold(MekaSuitMoreModules.KNOCKBACK_CONTROL_UNIT, 2);
            before = energy();
            LivingKnockBackEvent knockback = new LivingKnockBackEvent(target, player, 0.4F, 1, 0);
            combat.onLivingKnockback(knockback);
            check("2 Knockback Control Units add the strength of 2 levels for energy (" + knockback.getStrength() + ", " + (before - energy()) + ")",
                    Math.abs(knockback.getStrength() - 1.4F) < 1e-6 && (calculated ? before - energy() == 2 * 2 * 400 * LevelExperience.to(25) : energy() < before));
        }

        MekanismTweaks.enchantingModuleXPEnergyCalc = true;
        hold(MekaSuitMoreModules.LOOTING_AMPLIFICATION_UNIT, 3);
        double before = energy();
        for (int kill = 1; kill <= 2; kill++) {
            Victim killed = (Victim) unsafe.allocateInstance(Victim.class);
            for (int loot = 0; loot < 4; loot++) {
                LootingLevelEvent looting = new LootingLevelEvent(killed, new EntityDamageSource("player", player), 0);
                combat.onLootingLevel(looting);
                check("Kill " + kill + ", loot " + loot + ": Looting " + looting.getLootingLevel() + " for the energy of " + kill + " in all", looting.getLootingLevel() == 3 && before - energy() == kill * 3 * 4D * 400 * 1758);
            }
        }

        hold(MekaSuitMoreModules.SMELTING_UNIT, 1);
        before = energy();
        Method affordable = MekaToolSmeltingHandler.class.getDeclaredMethod("getAffordableCount", EntityPlayer.class, ItemStack.class, double.class, int.class);
        affordable.setAccessible(true);
        check("The Smelting Unit affords 5 items at 100 J each", affordable.invoke(null, player, held, 100D, 5).equals(5) && before - energy() == 500);

        float[] fall = new float[1];
        ImpactWaveHandler handler = new ImpactWaveHandler() {

            @Override
            public void onLivingFall(LivingFallEvent event) {
                fall[0] = event.getDistance();
            }

        };
        for (Method method : ImpactWaveHandler.class.getMethods())
            if (method.isAnnotationPresent(SubscribeEvent.class) && method.getParameterTypes()[0] == PlayerFlyableFallEvent.class) method.invoke(handler, new PlayerFlyableFallEvent(player, 30, 1));
        check("The Impact Wave hears of a flyable player's fall (" + fall[0] + ")", fall[0] == 30);
        System.exit(fails == 0 ? 0 : 1);
    }

    /** A charged Meka-Tool with the units of the module, on and at the highest stage. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void hold(ModuleData<?> type, int units) {
        held = new ItemStack(tool);
        for (int unit = 0; unit < units; unit++) tool.addModule(held, type);
        Module<?> module = ModuleHelper.get().load(held, (ModuleData) type);
        for (ModuleConfigItem setting : module.getConfigItems()) {
            if (setting.getName().equals(Module.ENABLED_KEY)) setting.set(true);
            else if (setting.getData() instanceof ModuleEnumData) {
                List<?> stages = ((ModuleEnumData<?>) setting.getData()).getEnums();
                setting.set(stages.get(stages.size() - 1));
            }
        }
        IEnergyContainer container = StorageUtils.getEnergyContainer(held, 0);
        container.setEnergy(container.getMaxEnergy());
    }

    private static double energy() {
        return StorageUtils.getEnergyContainer(held, 0).getEnergy();
    }

    private static class Victim extends EntityWitherSkeleton {

        private boolean alive;

        private Victim() {
            super(null);
        }

        @Override
        public boolean isEntityAlive() {
            return alive;
        }

    }

    private static class Survivor extends EntityPlayer {

        private Survivor() {
            super(null, null);
        }

        @Override
        public boolean isSpectator() {
            return false;
        }

        @Override
        public boolean isCreative() {
            return false;
        }

        @Override
        public ItemStack getHeldItemMainhand() {
            return held;
        }

    }

}
