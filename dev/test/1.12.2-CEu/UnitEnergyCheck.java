// devtest: with Mixins

import com.brandon3055.draconicevolution.entity.EntityChaosImplosion;
import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.api.energy.IEnergyContainer;
import mekanism.api.gear.IModule;
import mekanism.api.gear.ModuleData;
import mekanism.api.gear.config.ModuleEnumData;
import mekanism.common.Mekanism;
import mekanism.common.MekanismModules;
import mekanism.common.content.gear.IModuleContainerItem;
import mekanism.common.content.gear.Module;
import mekanism.common.content.gear.ModuleConfigItem;
import mekanism.common.content.gear.ModuleHelper;
import mekanism.common.item.ItemMekaTool;
import mekanism.common.item.armor.ItemMekaSuitBodyArmor;
import mekanism.common.item.armor.ItemMekaSuitBoots;
import mekanism.common.item.armor.ItemMekaSuitHelmet;
import mekanism.common.item.armor.ItemMekaSuitPants;
import mekanism.common.util.StorageUtils;
import moremekasuitmodules.common.MekaSuitMoreModules;
import moremekasuitmodules.common.content.gear.integration.draconicevolution.ModuleChaosVortexStabilizationUnit;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.CounterattackHandler;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ImpactWaveHandler;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ModularHighSpeedCoolingUnit;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ModuleHPBootsUnit;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ModuleImpactWaveUnit;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ModuleOreVisualEnhancementUnit;
import moremekasuitmodules.common.content.gear.mekanism.mekatool.MekaToolCombatHandler;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeMap;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttribute;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.entity.player.PlayerCapabilities;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraft.util.CooldownTracker;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.GameType;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/** What the units added past Mekanism's take from the gear they are in. */
public class UnitEnergyCheck extends Gear {

    static class Target extends Entity {

        float taken;
        boolean invulnerable;

        Target() { super(null); }

        @Override protected void entityInit() { }
        @Override protected void readEntityFromNBT(NBTTagCompound compound) { }
        @Override protected void writeEntityToNBT(NBTTagCompound compound) { }
        @Override public boolean canBeAttackedWithItem() { return true; }
        @Override public boolean hitByEntity(Entity entity) { return false; }

        @Override
        public boolean attackEntityFrom(DamageSource source, float amount) {
            taken = amount;
            return !invulnerable;
        }

    }

    static class Quiet extends TestWorld {

        List<Entity> implosions;
        long time;

        @Override public long getTotalWorldTime() { return time; }

        @Override
        @SuppressWarnings("unchecked")
        public <T extends Entity> List<T> getEntitiesWithinAABB(Class<? extends T> type, AxisAlignedBB area) {
            return implosions == null ? Collections.emptyList() : (List<T>) implosions;
        }

        @Override public void playSound(EntityPlayer player, double x, double y, double z, SoundEvent sound, SoundCategory category, float volume, float pitch) { }

    }

    public static void main(String[] args) throws Exception {
        setUp();
        MekanismTweaks.energyUsageXray = MekanismTweaks.energyUsageImpactWave = MekanismTweaks.energyUsageHP = 1000;
        MekanismTweaks.energyUsagePower = MekanismTweaks.energyUsageCounterattack = MekanismTweaks.energyUsageCooling = 100000;
        MekanismTweaks.energyUsageExecution = 1000000;
        checkStride();
        checkOreVisual();
        checkImpactWave();
        checkPower();
        checkCounterattack();
        checkExecution();
        checkHealth();
        checkCooling();
        checkCoolingUses();
        checkChaosVortex();
        System.exit(fails == 0 ? 0 : 1);
    }

    private static Wearer wearer() throws Exception {
        Wearer wearer = (Wearer) unsafe.allocateInstance(Wearer.class);
        wearer.world = (World) unsafe.allocateInstance(Quiet.class);
        set(World.class, "provider", wearer.world, new WorldProviderSurface());
        PlayerInteractionManager manager = new PlayerInteractionManager(wearer.world);
        set(PlayerInteractionManager.class, "gameType", manager, GameType.SURVIVAL);
        set(EntityPlayerMP.class, "interactionManager", wearer, manager);
        return wearer;
    }

    private static void checkStride() throws Exception {
        float walk = stride(1, false, false);
        check("8 Motorized Servo Units sneak 1.5 times as fast as a walk, and 4 at 0.9", Math.abs(stride(1.5F, true, false) / walk - 1.5) < 1e-6 && Math.abs(stride(0.9F, true, false) / walk - 0.9) < 1e-6);
        check("Neither those upright nor those in flight are faster", stride(1.5F, false, false) == walk && stride(5, true, true) == stride(1, false, true));
    }

    private static float stride(float forward, boolean sneaking, boolean flying) throws Exception {
        Wearer wearer = wearer();
        wearer.setEntityBoundingBox(new AxisAlignedBB(0, 0, 0, 1, 2, 1));
        wearer.capabilities = new PlayerCapabilities();
        wearer.capabilities.isFlying = flying;
        wearer.jumpMovementFactor = 0.02F;
        wearer.sneaking = sneaking;
        try {
            wearer.travel(0, 0, forward);
        } catch (IllegalStateException e) { }
        return wearer.stride;
    }

    private static void checkOreVisual() throws Exception {
        Wearer wearer = wearer();
        wearer.setUniqueId(new UUID(0, 1));
        ItemStack helmet = with(new ItemMekaSuitHelmet(), MekaSuitMoreModules.ORE_VISUAL_ENHANCEMENT_UNIT, 2);
        IModule<ModuleOreVisualEnhancementUnit> module = ((IModuleContainerItem) helmet.getItem()).getModule(helmet, MekaSuitMoreModules.ORE_VISUAL_ENHANCEMENT_UNIT);
        IEnergyContainer energy = StorageUtils.getEnergyContainer(helmet, 0);
        double cost = 1000D * module.getCustomInstance().getRange() * module.getCustomInstance().getRange();
        for (Object[] way : new Object[][]{{1000L, cost, 0D}, {10000L, cost, cost}, {10001L, cost, 0D}, {20000L, cost - 1, 0D}, {20001L, cost, cost}}) {
            ((Quiet) wearer.world).time = (long) way[0];
            energy.setEnergy((double) way[1]);
            try {
                module.getCustomInstance().tickServer(module, wearer);
            } catch (RuntimeException e) { }
            double paid = (double) way[1] - energy.getEnergy();
            check("A scan of " + module.getCustomInstance().getRange() + " blocks takes " + paid + " J of " + way[1] + " J at " + way[0], paid == (double) way[2]);
        }
    }

    private static void checkImpactWave() throws Exception {
        for (int distance : new int[]{40, 80}) {
            Wearer wearer = wearer();
            ItemStack boots = with(new ItemMekaSuitBoots(), MekaSuitMoreModules.IMPACT_WAVE_UNIT, 4);
            wearer.worn = new ItemStack[]{boots};
            Module<ModuleImpactWaveUnit> module = ModuleHelper.get().load(boots, MekaSuitMoreModules.IMPACT_WAVE_UNIT);
            for (ModuleConfigItem setting : module.getConfigItems()) if (setting.getName().equals(Module.ENABLED_KEY)) setting.set(true);
            ModuleImpactWaveUnit unit = module.getCustomInstance();
            double cost = 1000D * unit.getDamageMultiplier() * unit.getRadius() * unit.getRadius();
            IEnergyContainer energy = StorageUtils.getEnergyContainer(boots, 0);
            for (double stored : new double[]{cost - 1, cost}) {
                energy.setEnergy(stored);
                try {
                    new ImpactWaveHandler().onLivingFall(new LivingFallEvent(wearer, distance, 1));
                } catch (RuntimeException e) { }
                double paid = stored - energy.getEnergy();
                check("A fall of " + distance + " at damage " + unit.getDamageMultiplier() + " and radius " + unit.getRadius() + " takes " + paid + " J of " + stored + " J", cost > 0 && paid == (stored < cost ? 0 : cost));
            }
        }
    }

    private static void checkPower() throws Exception {
        for (Object[] way : new Object[][]{{false, false, 129F, 6400000D}, {false, true, 65F, 6400000D}, {true, false, 129F, 0D}}) {
            Wearer wearer = wearer();
            wearer.damage = 1 + 2 * 64;
            wearer.worn = new ItemStack[]{with(new ItemMekaSuitPants(), MekaSuitMoreModules.POWER_ENHANCEMENT_UNIT, 64), with(new ItemMekaSuitBodyArmor(), MekaSuitMoreModules.POWER_ENHANCEMENT_UNIT, 64)};
            IEnergyContainer legs = StorageUtils.getEnergyContainer(wearer.worn[0], 0), body = StorageUtils.getEnergyContainer(wearer.worn[1], 0);
            if ((boolean) way[1]) body.setEnergy(6300000);
            double legsBefore = legs.getEnergy(), bodyBefore = body.getEnergy();
            Target target = (Target) unsafe.allocateInstance(Target.class);
            target.invulnerable = (boolean) way[0];
            target.world = wearer.world;
            wearer.attackTargetEntityWithCurrentItem(target);
            double legsPaid = legsBefore - legs.getEnergy(), bodyPaid = bodyBefore - body.getEnergy();
            check("2 pieces of 64 Power Enhancement Units hit" + ((boolean) way[0] ? " in vain" : "") + " for " + target.taken + ", taking " + legsPaid + " J and " + bodyPaid + " J" + ((boolean) way[1] ? ", the latter without enough" : ""),
                    target.taken == (float) way[2] && legsPaid == (double) way[3] && bodyPaid == ((boolean) way[1] ? 0 : (double) way[3]));
        }
    }

    /** Alive with the health, taking or shrugging off what is returned. */
    static class Foe extends EntityZombie {

        float returned;
        boolean invulnerable;

        Foe() { super(null); }

        @Override public boolean isEntityAlive() { return true; }

        @Override
        public IAttributeInstance getEntityAttribute(IAttribute attribute) {
            IAttributeInstance instance = new AttributeMap().registerAttribute(attribute);
            instance.setBaseValue(100);
            return instance;
        }

        @Override
        public boolean attackEntityFrom(DamageSource source, float amount) {
            returned = amount;
            return !invulnerable;
        }

    }

    @SuppressWarnings("unchecked")
    private static Foe foe(World world, float health) throws Exception {
        Foe foe = (Foe) unsafe.allocateInstance(Foe.class);
        foe.world = world;
        Field parameter = EntityLivingBase.class.getDeclaredField("HEALTH");
        parameter.setAccessible(true);
        EntityDataManager data = new EntityDataManager(foe);
        data.register((DataParameter<Float>) parameter.get(null), health);
        set(Entity.class, "dataManager", foe, data);
        foe.setEntityBoundingBox(new AxisAlignedBB(0, 0, 0, 1, 2, 1));
        return foe;
    }

    /** 16 units in each of 2 pieces return 3.2 times the damage. */
    private static void checkCounterattack() throws Exception {
        for (int way = 0; way < 3; way++) {
            Wearer wearer = wearer();
            wearer.worn = new ItemStack[]{with(new ItemMekaSuitPants(), MekaSuitMoreModules.COUNTERATTACK_UNIT, 16), with(new ItemMekaSuitBodyArmor(), MekaSuitMoreModules.COUNTERATTACK_UNIT, 16)};
            for (ItemStack stack : wearer.worn) highest(stack, MekaSuitMoreModules.COUNTERATTACK_UNIT);
            IEnergyContainer legs = StorageUtils.getEnergyContainer(wearer.worn[0], 0), body = StorageUtils.getEnergyContainer(wearer.worn[1], 0);
            if (way == 1) body.setEnergy(1E6);
            double legsBefore = legs.getEnergy(), bodyBefore = body.getEnergy();
            Foe foe = foe(wearer.world, 100);
            foe.invulnerable = way == 2;
            new CounterattackHandler().onLivingAttack(new LivingAttackEvent(wearer, new EntityDamageSource("mob", foe), 10));
            double legsPaid = legsBefore - legs.getEnergy(), bodyPaid = bodyBefore - body.getEnergy();
            check("2 pieces of 16 Counterattack Units return " + foe.returned + " for 10" + (way == 2 ? " in vain" : "") + ", taking " + legsPaid + " J and " + bodyPaid + " J" + (way == 1 ? ", the latter without enough" : ""),
                    foe.returned == (way == 1 ? 16 : 32) && legsPaid == (way == 2 ? 0 : 1.6E6) && bodyPaid == (way == 0 ? 1.6E6 : 0));
        }
    }

    /** 10 units finish off 100 health at 20 left. */
    private static void checkExecution() throws Exception {
        for (Object[] way : new Object[][]{{30F, 15F, 15E6, true}, {60F, 15F, 0D, false}, {30F, 15F, 0D, true}}) {
            Wearer wearer = wearer();
            wearer.held = with(new ItemMekaTool(), MekaSuitMoreModules.EXECUTION_UNIT, 10);
            highest(wearer.held, MekaSuitMoreModules.EXECUTION_UNIT);
            IEnergyContainer energy = StorageUtils.getEnergyContainer(wearer.held, 0);
            boolean powered = (double) way[2] > 0, near = (boolean) way[3];
            if (near && !powered) energy.setEnergy(14E6);
            else energy.setEnergy(16E6);
            double before = energy.getEnergy();
            Foe foe = foe(wearer.world, (float) way[0]);
            LivingDamageEvent event = new LivingDamageEvent(foe, new EntityDamageSource("player", wearer), (float) way[1]);
            new MekaToolCombatHandler().onLivingDamage(event);
            check("A hit of 15 on " + way[0] + " of 100 health takes " + (before - energy.getEnergy()) + " J" + (near && !powered ? " without enough" : "") + " and leaves " + foe.getHealth(),
                    before - energy.getEnergy() == (double) way[2] && foe.getHealth() == (powered ? 0 : (float) way[0]));
        }
    }

    private static void checkHealth() throws Exception {
        check("They can be turned off, but Energy Units not", !MekaSuitMoreModules.HP_BOOTS_UNIT.isNoDisable() && MekanismModules.ENERGY_UNIT.isNoDisable());
        ItemMekaSuitPants item = new ItemMekaSuitPants();
        ItemStack pants = with(item, MekaSuitMoreModules.HP_BOOTS_UNIT, 64);
        IEnergyContainer energy = StorageUtils.getEnergyContainer(pants, 0);
        for (double stored : new double[]{64000, 63999}) {
            energy.setEnergy(stored);
            IModule<ModuleHPBootsUnit> module = item.getModule(pants, MekaSuitMoreModules.HP_BOOTS_UNIT);
            Multimap<String, AttributeModifier> attributes = HashMultimap.create();
            module.getCustomInstance().multimapModule(module, pants, EntityEquipmentSlot.LEGS, attributes);
            double health = attributes.get(SharedMonsterAttributes.MAX_HEALTH.getName()).stream().mapToDouble(AttributeModifier::getAmount).sum();
            module.getCustomInstance().tickServer(module, wearer());
            check("64 HP Enhancement Units with " + stored + " J add " + health + " health and leave " + energy.getEnergy() + " J", stored == 64000 ? health == 64 && energy.getEnergy() == 0 : health == 0 && energy.getEnergy() == stored);
        }
    }

    /** 16 units skip up to 16 ticks each tick. */
    private static void checkChaosVortex() throws Exception {
        check("Chaos Vortex Stabilization Units start enabled, and Counterattack Units do not", !MekaSuitMoreModules.CHAOS_VORTEX_STABILIZATION_UNIT.isDisabledByDefault() && MekaSuitMoreModules.COUNTERATTACK_UNIT.isDisabledByDefault());
        Mekanism.hooks.DraconicEvolution = true;
        MekanismTweaks.energyUsageChaosVortex = 300000000;
        for (double[] way : new double[][]{{1E9, 2, 2}, {5E8, 2, 1}, {2E8, 1, 0}}) {
            ItemStack body = new ItemStack(new ItemMekaSuitBodyArmor());
            IModuleContainerItem item = (IModuleContainerItem) body.getItem();
            for (int i = 0; i < 8; i++) item.addModule(body, MekanismModules.ENERGY_UNIT);
            for (int i = 0; i < 5; i++) item.addModule(body, MekaSuitMoreModules.CHAOS_VORTEX_STABILIZATION_UNIT);
            IEnergyContainer energy = StorageUtils.getEnergyContainer(body, 0);
            energy.setEnergy(way[0]);
            Wearer wearer = wearer();
            wearer.setEntityBoundingBox(new AxisAlignedBB(0, 0, 0, 1, 2, 1));
            List<Entity> implosions = new ArrayList<>();
            for (int i = 0; i < way[1]; i++) {
                Entity implosion = (Entity) unsafe.allocateInstance(EntityChaosImplosion.class);
                implosion.posX = 5;
                implosions.add(implosion);
            }
            ((Quiet) wearer.world).implosions = implosions;
            IModule<ModuleChaosVortexStabilizationUnit> module = item.getModule(body, MekaSuitMoreModules.CHAOS_VORTEX_STABILIZATION_UNIT);
            module.getCustomInstance().tickServer(module, wearer);
            long stopped = implosions.stream().filter(implosion -> implosion.isDead).count();
            int left = item.getModule(body, MekaSuitMoreModules.CHAOS_VORTEX_STABILIZATION_UNIT).getInstalledCount();
            double paid = way[0] - StorageUtils.getEnergyContainer(body, 0).getEnergy();
            check(stopped + " of " + (int) way[1] + " implosions are stopped with " + way[0] + " J, for " + paid + " J and leaving " + left + " of 5 units", stopped == way[2] && paid == way[2] * 3E8 && left == 5 - way[2]);
        }
    }

    /** Uses in a tick of what cools for 5 ticks, and in the next, the natural one of which comes first. */
    private static void checkCoolingUses() throws Exception {
        for (double stored : new double[]{1E7, 700000}) {
            ItemStack body = with(new ItemMekaSuitBodyArmor(), MekaSuitMoreModules.HIGH_SPEED_COOLING_UNIT, 16);
            IEnergyContainer energy = StorageUtils.getEnergyContainer(body, 0);
            energy.setEnergy(stored);
            Wearer wearer = wearer();
            wearer.inventory = new InventoryPlayer(wearer);
            wearer.inventory.mainInventory.set(3, new ItemStack(Items.ENDER_PEARL));
            CooldownTracker cooldowns = new CooldownTracker();
            set(EntityPlayer.class, "cooldownTracker", wearer, cooldowns);
            IModule<ModularHighSpeedCoolingUnit> module = ((IModuleContainerItem) body.getItem()).getModule(body, MekaSuitMoreModules.HIGH_SPEED_COOLING_UNIT);
            int[] uses = new int[3];
            for (int tick = 0; tick < 3; tick++) {
                wearer.ticksExisted++;
                cooldowns.tick();
                if (tick < 2) module.getCustomInstance().tickServer(module, wearer);
                for (; !cooldowns.hasCooldown(Items.ENDER_PEARL); uses[tick]++) cooldowns.setCooldown(Items.ENDER_PEARL, 5);
            }
            double paid = stored - energy.getEnergy();
            check("16 Cooling Unit Boosts with " + stored + " J let it be used " + Arrays.toString(uses) + " times, the last tick without the units, for " + paid + " J",
                    Arrays.equals(uses, stored > 700000 ? new int[]{4, 3, 0} : new int[]{2, 0, 0}) && paid == (stored > 700000 ? 3200000 : 700000));
        }
    }

    private static void checkCooling() throws Exception {
        for (double[] way : new double[][]{{1E7, 100, 16, 84}, {1E7, 5, 5, 0}, {350000, 100, 3, 97}, {1E7, 0, 0, 0}}) {
            ItemStack body = with(new ItemMekaSuitBodyArmor(), MekaSuitMoreModules.HIGH_SPEED_COOLING_UNIT, 16);
            IEnergyContainer energy = StorageUtils.getEnergyContainer(body, 0);
            energy.setEnergy(way[0]);
            Wearer wearer = wearer();
            wearer.inventory = new InventoryPlayer(wearer);
            wearer.inventory.mainInventory.set(3, new ItemStack(Items.ENDER_PEARL));
            set(EntityPlayer.class, "cooldownTracker", wearer, new CooldownTracker());
            if (way[1] > 0) wearer.getCooldownTracker().setCooldown(Items.ENDER_PEARL, (int) way[1]);
            IModule<ModularHighSpeedCoolingUnit> module = ((IModuleContainerItem) body.getItem()).getModule(body, MekaSuitMoreModules.HIGH_SPEED_COOLING_UNIT);
            module.getCustomInstance().tickServer(module, wearer);
            int left = Math.round(wearer.getCooldownTracker().getCooldown(Items.ENDER_PEARL, 0) * (float) way[1]);
            check("16 Cooling Unit Boosts with " + way[0] + " J leave " + left + " of " + way[1] + " ticks for " + (way[0] - energy.getEnergy()) + " J", left == way[3] && way[0] - energy.getEnergy() == way[2] * 100000);
        }
    }

    /** On, and at the last stage. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static void highest(ItemStack stack, ModuleData<?> type) {
        for (ModuleConfigItem setting : ((Module<?>) ModuleHelper.get().load(stack, (ModuleData) type)).getConfigItems()) {
            if (setting.getName().equals(Module.ENABLED_KEY)) setting.set(true);
            else if (setting.getData() instanceof ModuleEnumData) {
                List<?> stages = ((ModuleEnumData<?>) setting.getData()).getEnums();
                setting.set(stages.get(stages.size() - 1));
            }
        }
    }

}
