// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.MixinPlugin;
import dev.felnull.mekanismtweaks.ModPresence;
import mekanism.api.energy.IEnergizedItem;
import mekanism.common.item.ItemAtomicDisassembler;
import mekanism.common.item.ItemEnergized;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import shadows.ApotheosisObjects;
import shadows.ench.EnchModule;
import shadows.ench.enchantments.EnchantmentLifeMend;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.Random;

/** Apotheosis' Life Mending charges Mekanism's equipment for the health it takes to repair others, half of an XP's energy a durability. */
public class LifeMendingCheck extends Gear {

    static class Wearer extends EntityArmorStand {

        ItemStack held;
        float hurt;
        boolean hit;

        Wearer() { super(null); }

        @Override public ItemStack getItemStackFromSlot(EntityEquipmentSlot slot) { return slot == EntityEquipmentSlot.MAINHAND ? held : ItemStack.EMPTY; }

        @Override
        public boolean attackEntityFrom(DamageSource source, float amount) {
            hurt += amount;
            hit = true;
            return true;
        }

    }

    static class Always extends Random {

        @Override public int nextInt(int bound) { return 0; }

    }

    private static EnchModule module;

    public static void main(String[] args) throws Exception {
        setUp();
        Field mods = ModPresence.class.getDeclaredField("mods");
        set(mods, null, Collections.singleton("apotheosis"));
        Enchantment lifeMending = new EnchantmentLifeMend().setRegistryName("apotheosis", "life_mending");
        ForgeRegistries.ENCHANTMENTS.register(lifeMending);
        unsafe.ensureClassInitialized(ApotheosisObjects.class); // Its initializer sets null.
        set(ApotheosisObjects.class.getField("LIFE_MENDING"), null, lifeMending);
        module = (EnchModule) unsafe.allocateInstance(EnchModule.class);
        for (Field field : EnchModule.class.getDeclaredFields())
            if (field.getType() == EntityEquipmentSlot[].class) set(field, module, EntityEquipmentSlot.values());
        MekanismTweaks.energyPerXp = 400;
        MekanismTweaks.enableMending = true;

        ItemAtomicDisassembler item = new ItemAtomicDisassembler();
        ItemStack disassembler = new ItemStack(item);
        MekanismTweaks.allowMendingEnergyStorage = false;
        check("Mixins see Apotheosis", MixinPlugin.apotheosis);
        check("The Atomic Disassembler takes Life Mending", lifeMending.canApply(disassembler));
        check("Energy Tablet does not, while Mending on energy storages is not allowed", !lifeMending.canApply(new ItemStack(new ItemEnergized())));

        check("Without it nothing is charged", update(disassembler) == 0 && item.getEnergy(disassembler) == 0);
        disassembler.addEnchantment(lifeMending, 3);
        MekanismTweaks.enableMending = false;
        check("Disabled, it neither charges nor hits", !hit(disassembler) && item.getEnergy(disassembler) == 0);
        MekanismTweaks.enableMending = true;
        float hurt = update(disassembler);
        check("Level 3 charges 600 J for 2.1 health (" + item.getEnergy(disassembler) + " J, " + hurt + ")", item.getEnergy(disassembler) == 600 && Math.abs(hurt - 2.1F) < 0.001F);
        fill(item, disassembler, 250);
        hurt = update(disassembler);
        check("Lacking 250 J, it fills them for 0.7 health (" + hurt + ")", item.getMaxEnergy(disassembler) == item.getEnergy(disassembler) && Math.abs(hurt - 0.7F) < 0.001F);
        fill(item, disassembler, 150);
        check("Lacking less than a durability, it fills it without a hit", !hit(disassembler) && item.getMaxEnergy(disassembler) == item.getEnergy(disassembler));
        check("Full, it does not hit", !hit(disassembler));

        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.addEnchantment(lifeMending, 2);
        sword.setItemDamage(10);
        hurt = update(sword);
        check("Others are repaired as before (" + sword.getItemDamage() + ", " + hurt + ")", sword.getItemDamage() == 8 && Math.abs(hurt - 1.4F) < 0.001F);
        System.exit(fails == 0 ? 0 : 1);
    }

    private static void fill(IEnergizedItem item, ItemStack stack, double lacking) {
        item.setEnergy(stack, item.getMaxEnergy(stack) - lacking);
    }

    private static float update(ItemStack held) throws Exception {
        return wearer(held).hurt;
    }

    private static boolean hit(ItemStack held) throws Exception {
        return wearer(held).hit;
    }

    private static Wearer wearer(ItemStack held) throws Exception {
        Wearer wearer = (Wearer) unsafe.allocateInstance(Wearer.class);
        wearer.held = held;
        wearer.world = (World) unsafe.allocateInstance(TestWorld.class);
        set(World.class.getField("rand"), wearer.world, new Always());
        module.lifeMend(new LivingUpdateEvent(wearer));
        return wearer;
    }

    private static void set(Field field, Object object, Object value) {
        if (Modifier.isStatic(field.getModifiers())) unsafe.putObject(unsafe.staticFieldBase(field), unsafe.staticFieldOffset(field), value);
        else unsafe.putObject(object, unsafe.objectFieldOffset(field), value);
    }

}
