// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import dev.felnull.mekanismtweaks.module.StageLabels;
import mekanism.api.gear.ModuleData;
import mekanism.api.gear.config.ModuleEnumData;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.MekanismModules;
import mekanism.common.content.gear.IModuleContainerItem;
import mekanism.common.content.gear.Module;
import mekanism.common.content.gear.ModuleConfigItem;
import mekanism.common.content.gear.ModuleHelper;
import mekanism.common.item.ItemMekaTool;
import mekanism.common.item.armor.ItemMekaSuitBodyArmor;
import mekanism.common.item.armor.ItemMekaSuitBoots;
import mekanism.common.item.armor.ItemMekaSuitPants;
import mekanism.common.tile.TileEntityModificationStation;
import mekanism.common.util.StorageUtils;
import mekanism.generators.common.GeneratorsModules;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.EnchantmentFrostWalker;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AbstractAttributeMap;
import net.minecraft.entity.ai.attributes.AttributeMap;
import net.minecraft.entity.ai.attributes.IAttribute;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.init.Blocks;
import net.minecraft.init.Enchantments;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.DimensionType;
import net.minecraft.world.World;
import net.minecraft.world.WorldProvider;
import net.minecraftforge.common.util.FakePlayer;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/** What the units' levels do, and the energy they take or make. */
public class UnitEffectsCheck extends Gear {

    /** Water below 64, and what is put in it. */
    public static class Pond extends TestWorld {

        Set<BlockPos> frozen;
        Block around;

        @Override public IBlockState getBlockState(BlockPos pos) { return (pos.getY() < 64 ? frozen.contains(pos) ? Blocks.FROSTED_ICE : Blocks.WATER : around).getDefaultState(); }
        @Override public boolean setBlockState(BlockPos pos, IBlockState state) { return frozen.add(pos.toImmutable()); }
        @Override public boolean mayPlace(Block block, BlockPos pos, boolean skipCollision, EnumFacing side, Entity placer) { return true; }
        @Override public void scheduleUpdate(BlockPos pos, Block block, int delay) { }

    }

    private static class Wearer extends FakePlayer {

        ItemStack worn;
        AttributeMap attributes;
        boolean burning;

        private Wearer() { super(null, null); }

        @Override public ItemStack getItemStackFromSlot(EntityEquipmentSlot slot) { return worn; }
        @Override public AbstractAttributeMap getAttributeMap() { return attributes; }
        @Override public IAttributeInstance getEntityAttribute(IAttribute attribute) { return attributes.getAttributeInstance(attribute); }
        @Override public void heal(float amount) { setHealth(getHealth() + amount); }
        @Override public boolean isCreative() { return false; }
        @Override public boolean isSpectator() { return false; }
        @Override public boolean isBurning() { return burning; }
        @Override public boolean isSneaking() { return false; }
        @Override public Random getRNG() { return new Random(1); }

    }

    private static Pond pond;
    private static Wearer wearer;

    private static Field field(Class<?> owner, String name) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        setUp();
        pond = (Pond) unsafe.allocateInstance(Pond.class);
        pond.frozen = new HashSet<>();
        pond.around = Blocks.AIR;
        wearer = (Wearer) unsafe.allocateInstance(Wearer.class);
        wearer.world = pond;
        wearer.attributes = new AttributeMap();
        wearer.attributes.registerAttribute(SharedMonsterAttributes.MAX_HEALTH);
        EntityDataManager data = new EntityDataManager(wearer);
        data.register((DataParameter<Float>) field(EntityLivingBase.class, "HEALTH").get(null), 20F);
        unsafe.putObject(wearer, unsafe.objectFieldOffset(field(Entity.class, "dataManager")), data);
        wearer.onGround = true;
        wearer.posX = wearer.posZ = 0.5;
        wearer.posY = 64;
        wearer.setEntityBoundingBox(new AxisAlignedBB(0.2, 64, 0.2, 0.8, 65.8, 0.8));

        check("Fortune III takes 4 times the experience of level 33 for each of 3 units (" + ModuleEffect.enchantingEnergy(Enchantments.FORTUNE, 3) + ")", ModuleEffect.enchantingEnergy(Enchantments.FORTUNE, 3) == 3 * 4 * 400 * 1758);
        checkSliders();
        checkFrostWalker();
        checkHealth();
        checkGeothermal();
        checkStation();
        float[][] label = StageLabels.place(new float[]{20}, 0, 10, 80, 0.7F, 2);
        check("A slider of one option has its label at the start", label.length == 1 && label[0][0] >= 0 && label[0][1] > label[0][0] && label[0][1] < 30);
        System.exit(fails == 0 ? 0 : 1);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Module<?> load(ItemStack stack, ModuleData<?> type) {
        return ModuleHelper.get().load(stack, (ModuleData) type);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void choose(ItemStack stack, ModuleData<?> type, String name, int option) {
        for (ModuleConfigItem item : load(stack, type).getConfigItems())
            if (item.getName().equals(name)) item.set((Enum) ((ModuleEnumData<?>) item.getData()).getEnums().get(option), null);
    }

    private static void checkSliders() {
        ItemStack tool = with(new ItemMekaTool(), MekanismModules.FORTUNE_UNIT, 5);
        enchant(tool, Enchantments.FORTUNE, 3);
        check("5 Fortune Units and a book of Fortune III: Fortune 8", level(tool, Enchantments.FORTUNE) == 8);
        choose(tool, MekanismModules.FORTUNE_UNIT, "fortune_level", 1);
        check("Fortune Level 2 leaves 5 (" + level(tool, Enchantments.FORTUNE) + ")", level(tool, Enchantments.FORTUNE) == 5);
        ((IModuleContainerItem) tool.getItem()).addModule(tool, MekanismModules.FORTUNE_UNIT);
        check("A unit more leaves the level chosen", level(tool, Enchantments.FORTUNE) == 5);
        choose(tool, MekanismModules.FORTUNE_UNIT, "fortune_level", 5);
        ((IModuleContainerItem) tool.getItem()).addModule(tool, MekanismModules.FORTUNE_UNIT);
        check("At the last level, a unit more adds one (" + level(tool, Enchantments.FORTUNE) + ")", level(tool, Enchantments.FORTUNE) == 10);
        ((IModuleContainerItem) tool.getItem()).removeModule(tool, MekanismModules.FORTUNE_UNIT);
        check("And a unit less takes one", level(tool, Enchantments.FORTUNE) == 9);
    }

    private static double freeze(ItemStack boots) {
        wearer.worn = boots;
        pond.frozen.clear();
        double before = StorageUtils.getStoredEnergy(boots);
        EnchantmentFrostWalker.freezeNearby(wearer, pond, new BlockPos(0, 64, 0), level(boots, Enchantments.FROST_WALKER));
        return before - StorageUtils.getStoredEnergy(boots);
    }

    /** Those of a radius, as the enchantment takes them from the center of the block stood on. */
    private static int blocks(int radius) {
        int blocks = 0;
        double reach = radius + 1;
        for (int x = -99; x <= 99; x++) for (int z = -99; z <= 99; z++) if (x * x + z * z + 0.25 <= reach * reach) blocks++;
        return blocks;
    }

    private static void checkFrostWalker() {
        MekanismTweaks.maxEnergyUnit = 8;
        ModuleData<?> type = MekanismModules.FROST_WALKER_UNIT;
        for (int units : new int[]{1, 2, 16}) for (int radius = 0; radius <= units + 1; radius += units == 16 ? 17 : 1) {
            ItemStack boots = with(new ItemMekaSuitBoots(), type, units);
            choose(boots, type, "frosting_radius", radius);
            for (int unit = 0; unit < 8; unit++) ((IModuleContainerItem) boots.getItem()).addModule(boots, MekanismModules.ENERGY_UNIT);
            StorageUtils.getEnergyContainer(boots, 0).setEnergy(StorageUtils.getEnergyContainer(boots, 0).getMaxEnergy());
            double step = 0.04 * ModuleEffect.enchantingEnergy(Enchantments.FROST_WALKER, Math.max(1, radius - 1)), used = freeze(boots);
            check(String.format("%d Frost Walker Units at radius %d freeze %d for %.0f J", units, radius, pond.frozen.size(), used),
                    pond.frozen.size() == blocks(radius) && Math.abs(used - step) < 1);
        }
        ItemStack boots = with(new ItemMekaSuitBoots(), type, 1);
        StorageUtils.getEnergyContainer(boots, 0).setEnergy(0);
        freeze(boots);
        check("Without energy the units freeze none", pond.frozen.isEmpty());
        boots = with(new ItemMekaSuitBoots(), type, 0);
        enchant(boots, Enchantments.FROST_WALKER, 2);
        check("A book's Frost Walker II is free", freeze(boots) == 0 && !pond.frozen.isEmpty());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static double tick(ItemStack stack, ModuleData<?> type) {
        double before = StorageUtils.getStoredEnergy(stack);
        Module module = load(stack, type);
        module.getCustomInstance().tickServer(module, wearer);
        return StorageUtils.getStoredEnergy(stack) - before;
    }

    private static void checkHealth() {
        ItemStack suit = with(new ItemMekaSuitBodyArmor(), MekanismModules.HEALTH_REGENERATION_UNIT, 1);
        for (float health : new float[]{5, 19.9F}) {
            wearer.setHealth(health);
            double used = -tick(suit, MekanismModules.HEALTH_REGENERATION_UNIT);
            check("Restoring " + (wearer.getHealth() - health) + " takes " + used + " J", wearer.getHealth() > health && Math.abs(used - (wearer.getHealth() - health) * 1e6) < 1);
        }
        StorageUtils.getEnergyContainer(suit, 0).setEnergy(1e5);
        wearer.setHealth(5);
        double used = -tick(suit, MekanismModules.HEALTH_REGENERATION_UNIT);
        check("100000 J restore " + (wearer.getHealth() - 5), Math.abs(wearer.getHealth() - 5.1) < 1e-5 && Math.abs(used - 1e5) < 1);
    }

    private static void checkGeothermal() throws Exception {
        ItemStack suit = with(new ItemMekaSuitPants(), GeneratorsModules.GEOTHERMAL_GENERATOR_UNIT, 8);
        for (boolean nether : new boolean[]{false, true}) for (boolean burning : new boolean[]{false, true}) {
            WorldProvider provider = new WorldProvider() {

                @Override
                public DimensionType getDimensionType() {
                    return nether ? DimensionType.NETHER : DimensionType.OVERWORLD;
                }

            };
            provider.setDimension(nether ? -1 : 0);
            unsafe.putObject(pond, unsafe.objectFieldOffset(World.class.getField("provider")), provider);
            wearer.burning = burning;
            StorageUtils.getEnergyContainer(suit, 0).setEnergy(0);
            double made = tick(suit, GeneratorsModules.GEOTHERMAL_GENERATOR_UNIT), degrees = burning ? 200 : nether ? 30 : 0;
            check("8 Geothermal Generator Units make " + made + " J/t" + (nether ? " in the Nether" : "") + (burning ? " on fire" : ""), Math.abs(made - 8 * 10.5 * degrees) < 1e-3);
        }
    }

    private static void checkStation() throws Exception {
        ItemStack modules = MekanismModules.FORTUNE_UNIT.getStack();
        check("Module items stack up to 64 (" + modules.getMaxStackSize() + ")", modules.getMaxStackSize() == 64);
        TileEntityModificationStation station = place(new TileEntityModificationStation(), 0);
        IInventorySlot moduleSlot = (IInventorySlot) field(TileEntityModificationStation.class, "moduleSlot").get(station), containerSlot = (IInventorySlot) field(TileEntityModificationStation.class, "containerSlot").get(station);
        ItemMekaTool tool = new ItemMekaTool();
        ModuleHelper.get().setSupported(tool, MekanismModules.FORTUNE_UNIT);
        for (int[] amount : new int[][]{{0, 5}, {5, 64}, {10, 6}}) {
            modules = MekanismModules.FORTUNE_UNIT.getStack();
            modules.setCount(amount[1]);
            moduleSlot.setStack(modules);
            containerSlot.setStack(with(tool, MekanismModules.FORTUNE_UNIT, amount[0]));
            for (int i = 0; i < station.ticksRequired; i++) tick(station);
            int installed = load(containerSlot.getStack(), MekanismModules.FORTUNE_UNIT).getInstalledCount(), left = moduleSlot.getStack().getCount();
            check(amount[1] + " more on " + amount[0] + " at once: " + installed + ", " + left + " left", installed == Math.min(16, amount[0] + amount[1]) && left == amount[0] + amount[1] - installed);
        }
    }

}
