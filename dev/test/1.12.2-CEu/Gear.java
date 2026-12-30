import cofh.core.enchantment.EnchantmentHolding;
import cofh.core.init.CoreEnchantments;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.ModPresence;
import mekanism.api.energy.IEnergyContainer;
import mekanism.api.energy.IStrictEnergyHandler;
import mekanism.api.gear.ModuleData;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.content.gear.IModuleContainerItem;
import mekanism.common.util.StorageUtils;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeMap;
import net.minecraft.entity.ai.attributes.IAttribute;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatBase;
import net.minecraft.util.EnumHand;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;

/** Mekanism's gear with modules and enchantments, and the one who wears it, for the tests run with the Mixins. */
public class Gear extends Machines {

    private static int nextItem;

    static class Wearer extends FakePlayer {

        float stride;

        ItemStack[] worn;
        ItemStack held;
        boolean sneaking;
        double damage;

        Wearer() { super(null, null); }

        @Override public boolean isCreative() { return false; }
        @Override public boolean isSpectator() { return false; }
        @Override public boolean isSneaking() { return sneaking; }
        @Override public boolean isRiding() { return false; }
        @Override public boolean isSprinting() { return false; }
        @Override public boolean isOnLadder() { return false; }
        @Override public boolean isInWater() { return false; }
        @Override public Iterable<ItemStack> getArmorInventoryList() { return Arrays.asList(worn); }
        @Override public ItemStack getHeldItemMainhand() { return held == null ? ItemStack.EMPTY : held; }

        @Override
        public ItemStack getItemStackFromSlot(EntityEquipmentSlot slot) {
            if (worn != null) for (ItemStack stack : worn) if (((ItemArmor) stack.getItem()).armorType == slot) return stack;
            return ItemStack.EMPTY;
        }

        @Override public ItemStack getHeldItem(EnumHand hand) { return ItemStack.EMPTY; }
        @Override public float getCooledAttackStrength(float adjust) { return 1; }
        @Override public boolean isInLava() { return false; }
        @Override public boolean isElytraFlying() { return false; }

        /** As fast as vanilla goes by the keys, and no further into the tick. */
        @Override
        public void moveRelative(float strafe, float up, float forward, float friction) {
            stride = friction * Math.min(1, forward);
            throw new IllegalStateException();
        }

        @Override public void resetCooldown() { }
        @Override public void setLastAttackedEntity(Entity entity) { }
        @Override public void addExhaustion(float exhaustion) { }
        @Override public void addStat(StatBase stat, int amount) { }
        @Override public void onCriticalHit(Entity entity) { }

        @Override
        public IAttributeInstance getEntityAttribute(IAttribute attribute) {
            IAttributeInstance instance = new AttributeMap().registerAttribute(attribute);
            if (attribute == SharedMonsterAttributes.ATTACK_DAMAGE) instance.setBaseValue(damage);
            return instance;
        }

    }

    static void setUp() throws Exception {
        Machines.setUp();
        Capabilities.STRICT_ENERGY_CAPABILITY = capability(IStrictEnergyHandler.class);
        CapabilityFluidHandler.FLUID_HANDLER_ITEM_CAPABILITY = capability(IFluidHandlerItem.class);
    }

    /** CoFH Core's Holding, which MixinPlugin reads once. */
    static void enableHolding() throws Exception {
        Field mods = ModPresence.class.getDeclaredField("mods");
        mods.setAccessible(true);
        mods.set(null, new HashSet<>(Collections.singleton("cofhcore")));
        EnchantmentHolding holding = new EnchantmentHolding("mekanismtweaks:dev_holding");
        ForgeRegistries.ENCHANTMENTS.register(holding);
        CoreEnchantments.holding = holding;
        EnchantmentHolding.enable = true;
        MekanismTweaks.enableHolding = MekanismTweaks.allowHoldingInductionMatrix = MekanismTweaks.allowHoldingLasers = MekanismTweaks.allowHoldingMultiblockHousing = MekanismTweaks.allowHoldingReactorController = MekanismTweaks.allowHoldingSalinationController
                = MekanismTweaks.allowHoldingSteamParts = MekanismTweaks.allowHoldingFissionFuel = MekanismTweaks.allowHoldingSuperchargedCoil = true;
    }

    /** Fully charged, with the units. */
    static ItemStack with(Item item, ModuleData<?> type, int units) {
        ItemStack stack = new ItemStack(item);
        for (int i = 0; i < units; i++) ((IModuleContainerItem) item).addModule(stack, type);
        IEnergyContainer energy = StorageUtils.getEnergyContainer(stack, 0);
        energy.setEnergy(energy.getMaxEnergy());
        return stack;
    }

    static int level(ItemStack stack, Enchantment enchantment) {
        return EnchantmentHelper.getEnchantmentLevel(enchantment, stack);
    }

    /** The stack saved and loaded, for which its item is registered. */
    static ItemStack kept(ItemStack stack) throws Exception {
        if (Item.getIdFromItem(stack.getItem()) <= 0) register(4000 + nextItem++, stack.getItem());
        return new ItemStack(stack.serializeNBT());
    }

    /** As the anvil gives a book's level. */
    static void enchant(ItemStack stack, Enchantment enchantment, int level) {
        Map<Enchantment, Integer> enchantments = EnchantmentHelper.getEnchantments(stack);
        if (level > 0) enchantments.put(enchantment, level);
        EnchantmentHelper.setEnchantments(enchantments, stack);
    }

}
