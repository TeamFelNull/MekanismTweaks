// devtest: with Mixins

import java.lang.reflect.Method;
import dev.felnull.mekanismtweaks.enchant.LevelExperience;
import dev.felnull.mekanismtweaks.module.EnchantingUnits;
import mekanism.api.energy.IEnergizedItem;
import mekanism.mekasuit.api.gear.ModuleType;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentFrostWalker;
import net.minecraft.entity.Entity;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeMap;
import net.minecraft.entity.ai.attributes.IAttribute;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.entity.player.PlayerCapabilities;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.DimensionType;
import net.minecraft.world.World;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.common.util.FakePlayer;
import sun.misc.Unsafe;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.ModPresence;
import dev.felnull.mekanismtweaks.misc.MekaGearLevels.Blasting;
import dev.felnull.mekanismtweaks.misc.MekaGearLevels.VeinTargets;
import dev.felnull.mekanismtweaks.misc.MiningPower;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import mekanism.mekasuit.api.gear.ModuleTarget;
import mekanism.mekasuit.common.content.gear.MekaSuitMobilityHelper;
import mekanism.mekasuit.common.content.gear.MekaSuitModules;
import mekanism.mekasuit.common.content.gear.MekaToolModuleHelper;
import mekanism.mekasuit.common.content.gear.ModuleContainer;
import mekanism.mekasuit.common.item.ItemMekaSuitArmor;
import mekanism.mekasuit.common.item.ItemMekaTool;
import mekanism.mekasuit.common.content.gear.MekaSuitChargeDistributionHelper;
import mekanism.mekasuit.common.config.MekaSuitConfig;
import mekanism.mekasuit.common.item.ItemMekaSuitBodyarmor;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fml.relauncher.FMLInjectionData;

import java.util.Arrays;
import java.util.ArrayList;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.Collections;

public class MekaGearCheck {

    /** As the game does from its own player, which there is none of here. */
    private static void addUpExperience(Unsafe unsafe) throws Exception {
        Method addUp = LevelExperience.class.getDeclaredMethod("addUp", EntityPlayer.class, int.class, double.class);
        addUp.setAccessible(true);
        addUp.invoke(null, unsafe.allocateInstance(FakePlayer.class), 100000, Double.MAX_VALUE);
    }

    public static void main(String[] args) throws Exception {
        Launch.minecraftHome = Files.createTempDirectory("mekanismtweaks-devtest").toFile();
        Field home = FMLInjectionData.class.getDeclaredField("minecraftHome");
        home.setAccessible(true);
        home.set(null, Launch.minecraftHome);
        Field mods = ModPresence.class.getDeclaredField("mods");
        mods.setAccessible(true);
        mods.set(null, Collections.singleton("mekanismmekasuit"));
        Bootstrap.register();
        Field theUnsafe = Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        addUpExperience((Unsafe) theUnsafe.get(null));
        MekanismTweaks.maxAttack = MekanismTweaks.maxFarming = MekanismTweaks.maxJump = MekanismTweaks.maxMagnet = 100;
        ItemStack tool = new ItemStack(new ItemMekaTool());
        ModuleContainer tools = ModuleContainer.fromStack(tool, ModuleTarget.MEKA_TOOL);
        tools.install(MekaSuitModules.EXCAVATION_ESCALATION_UNIT, 8);
        tools.setMode(MekaSuitModules.EXCAVATION_ESCALATION_UNIT, "lunatic");
        tools.install(MekaSuitModules.ATTACK_AMPLIFICATION_UNIT, 8);
        tools.setMode(MekaSuitModules.ATTACK_AMPLIFICATION_UNIT, "stage8");
        tools.install(MekaSuitModules.BLASTING_UNIT, 8);
        tools.setMode(MekaSuitModules.BLASTING_UNIT, "ultimate");
        tools.install(MekaSuitModules.VEIN_MINING_UNIT, 8);
        tools.setMode(MekaSuitModules.VEIN_MINING_UNIT, "ultimate");
        tools.install(MekaSuitModules.FARMING_UNIT, 8);
        tools.setMode(MekaSuitModules.FARMING_UNIT, "stage8");
        tools.save(tool);
        check("Eight tool units expose working settings beyond stage four",
                MekaToolModuleHelper.getEfficiency(tool) == 2048 && MekaToolModuleHelper.getAttackDamage(tool) == 64
                        && MekaToolModuleHelper.getBlastingRadius(tool) == 8 && MekaToolModuleHelper.getVeinMiningRange(tool) == 16
                        && MekaToolModuleHelper.getFarmingDiameter(tool) == 15);
        checkHydrostaticRepulsor();
        checkKept();
        checkEnchantingUnits();
        ItemStack boots = new ItemStack(new ItemMekaSuitArmor(EntityEquipmentSlot.FEET));
        ModuleContainer equipment = ModuleContainer.fromStack(boots, ModuleTarget.BOOTS);
        equipment.install(MekaSuitModules.HYDRAULIC_PROPULSION_UNIT, 8);
        equipment.setEnumConfig(MekaSuitModules.HYDRAULIC_PROPULSION_UNIT, "step_assist", "stage8");
        equipment.install(MekaSuitModules.MAGNETIC_ATTRACTION_UNIT, 8);
        equipment.setEnumConfig(MekaSuitModules.MAGNETIC_ATTRACTION_UNIT, "range", "stage8");
        equipment.save(boots);
        check("Eight units reach step assist 4 and magnetic range 64",
                MekaSuitMobilityHelper.getStepHeight(boots) == 4 && MekaSuitMobilityHelper.getMagneticRange(boots) == 64);

        for (int units : new int[]{20, 100}) {
            ItemStack more = tool.copy();
            ModuleContainer moreTools = ModuleContainer.fromStack(more, ModuleTarget.MEKA_TOOL);
            moreTools.get(MekaSuitModules.ATTACK_AMPLIFICATION_UNIT).setInstalledCount(units);
            moreTools.get(MekaSuitModules.FARMING_UNIT).setInstalledCount(units);
            String last = "stage" + units;
            moreTools.setMode(MekaSuitModules.ATTACK_AMPLIFICATION_UNIT, last);
            moreTools.setMode(MekaSuitModules.FARMING_UNIT, last);
            moreTools.save(more);
            ItemStack moreBoots = boots.copy();
            ModuleContainer moreEquipment = ModuleContainer.fromStack(moreBoots, ModuleTarget.BOOTS);
            moreEquipment.get(MekaSuitModules.HYDRAULIC_PROPULSION_UNIT).setInstalledCount(units);
            moreEquipment.get(MekaSuitModules.MAGNETIC_ATTRACTION_UNIT).setInstalledCount(units);
            moreEquipment.setEnumConfig(MekaSuitModules.HYDRAULIC_PROPULSION_UNIT, "step_assist", last);
            moreEquipment.setEnumConfig(MekaSuitModules.MAGNETIC_ATTRACTION_UNIT, "range", last);
            moreEquipment.save(moreBoots);
            int attack = MekaToolModuleHelper.getAttackDamage(more), farming = MekaToolModuleHelper.getFarmingDiameter(more);
            float step = MekaSuitMobilityHelper.getStepHeight(moreBoots), magnet = MekaSuitMobilityHelper.getMagneticRange(moreBoots);
            check(units + " units reach attack " + attack + ", farming " + farming + ", step " + step + " and magnetic range " + magnet, units == 20
                    ? attack == 160 && farming == 39 && step == 10 && magnet == 400 : attack == 800 && farming == 199 && step == 50 && magnet == 1024);
        }

        MekanismTweaks.veinSizePerBlasting = 1;
        MekanismTweaks.veinSizePerRange = 16;
        Blasting<String, Integer> area = new Blasting<>(1, 3, 3);
        area.put("aimed", 0, 0, 0);
        area.put("ore", 0, 0, 1);
        area.put("apart", 0, 1, -1);
        area.put("behind", 0, -1, 1);
        check("Off a vein, the area keeps every block but the veins'",
                new ArrayList<>(area.only(block -> !block.equals("ore")).keySet()).equals(Arrays.asList("aimed", "apart", "behind"))
                        && area.origin().keySet().equals(Collections.singleton("aimed")));
        VeinTargets<Object> targets = new VeinTargets<>(16, new Blasting<>(8, 16, 17));
        check("The total budget counts Blasting roots and uses the plane's geometric area", targets.extraBlocks(1, 32) == 4222 - 32);
        int step = MiningPower.chebyshevDistance(1, -1, 1), jump = MiningPower.chebyshevDistance(2, 1, 0);
        check("Chebyshev distance charges one for a diagonal step and four for a two-block jump",
                step == 1 && jump == 2 && Math.abs(targets.nextCost(640, jump) - 4 * targets.nextCost(640, step)) <= 3);

        MekanismTweaks.maxMiningSpeed = 1;
        MekanismTweaks.maxBlasting = 4;
        tools = ModuleContainer.fromStack(tool, ModuleTarget.MEKA_TOOL);
        check("A lower cap limits already installed units", tools.getInstalledCount(MekaSuitModules.EXCAVATION_ESCALATION_UNIT) == 1
                && tools.getInstalledCount(MekaSuitModules.BLASTING_UNIT) == 4);
    }

    /** The Hydrostatic Repulsor Units give no Depth Strider and take away what Mekanism CE's had given, and the book's stays, on vanilla leggings too. */
    /** Gear from without MekanismTweaks, where the levels of the units are on the gear itself. */
    private static void checkKept() {
        MekanismTweaks.maxFortune = MekanismTweaks.maxFrostWalker = 16;
        ItemStack tool = new ItemStack(new ItemMekaTool()), boots = new ItemStack(new ItemMekaSuitArmor(EntityEquipmentSlot.FEET));
        ModuleContainer fortune = ModuleContainer.fromStack(tool, ModuleTarget.MEKA_TOOL), frostWalker = ModuleContainer.fromStack(boots, ModuleTarget.BOOTS);
        fortune.install(MekaSuitModules.FORTUNE_UNIT, 3);
        frostWalker.install(MekaSuitModules.FROST_WALKER_UNIT, 2);
        for (boolean on : new boolean[]{true, false}) {
            fortune.setEnabled(MekaSuitModules.FORTUNE_UNIT, on);
            fortune.save(tool);
            frostWalker.setEnabled(MekaSuitModules.FROST_WALKER_UNIT, on);
            frostWalker.save(boots);
            for (int book : new int[]{0, 2}) {
                ItemStack keptTool = kept(tool, Enchantments.FORTUNE, 3 + book), keptBoots = kept(boots, Enchantments.FROST_WALKER, 2 + book);
                check("Kept with the units " + (on ? "on" : "off") + " and " + book + " more levels: all work, " + (on ? book : "all") + " its own",
                        EnchantmentHelper.getEnchantmentLevel(Enchantments.FORTUNE, keptTool) == 3 + book && own(keptTool, Enchantments.FORTUNE) == (on ? book : 3 + book)
                                && EnchantmentHelper.getEnchantmentLevel(Enchantments.FROST_WALKER, keptBoots) == 2 + book && own(keptBoots, Enchantments.FROST_WALKER) == (on ? book : 2 + book));
            }
        }
    }

    private static ItemStack kept(ItemStack stack, Enchantment enchantment, int level) {
        ItemStack written = new ItemStack(Items.STICK);
        written.addEnchantment(enchantment, level);
        NBTTagCompound tag = stack.getTagCompound().copy();
        tag.removeTag("MekanismTweaksModuleEnchantments");
        tag.setTag("ench", written.getEnchantmentTagList());
        ItemStack kept = new ItemStack(stack.getItem());
        kept.setTagCompound(tag);
        return kept;
    }

    private static int own(ItemStack stack, Enchantment enchantment) {
        return EnchantmentHelper.getEnchantments(stack).getOrDefault(enchantment, 0);
    }

    private static void checkHydrostaticRepulsor() {
        MekanismTweaks.allowAdditiveEnchantModularGear = true;
        ItemStack pants = new ItemStack(new ItemMekaSuitArmor(EntityEquipmentSlot.LEGS));
        ModuleContainer modules = ModuleContainer.fromStack(pants, ModuleTarget.PANTS);
        modules.install(MekaSuitModules.HYDROSTATIC_REPULSOR_UNIT, 3);
        modules.save(pants);
        ItemStack old = pants.copy(), leggings = new ItemStack(Items.DIAMOND_LEGGINGS);
        old.addEnchantment(Enchantments.DEPTH_STRIDER, 3); // As Mekanism CE's gave it without MekanismTweaks.
        old.getTagCompound().removeTag("MekanismTweaksModuleEnchantments");
        old.setTagCompound(old.getTagCompound());
        leggings.addEnchantment(Enchantments.DEPTH_STRIDER, 3);
        pants.addEnchantment(Enchantments.DEPTH_STRIDER, 2);
        for (ItemStack stack : new ItemStack[]{pants, old, leggings, ItemStack.EMPTY}) MekaSuitMobilityHelper.synchronizeMovementEnchantments(stack, ItemStack.EMPTY);
        check("3 Hydrostatic Repulsor Units leave a book's Depth Strider II", EnchantmentHelper.getEnchantmentLevel(Enchantments.DEPTH_STRIDER, pants) == 2);
        check("The modules' Depth Strider from before MekanismTweaks goes", EnchantmentHelper.getEnchantmentLevel(Enchantments.DEPTH_STRIDER, old) == 0);
        check("Vanilla leggings keep their Depth Strider", EnchantmentHelper.getEnchantmentLevel(Enchantments.DEPTH_STRIDER, leggings) == 3);
        check("The empty stack stays untouched", !ItemStack.EMPTY.hasTagCompound());
    }

    /** Soul sand to walk on, water around, and what is put in it. */
    public static class Pond extends World {

        Set<BlockPos> frozen;
        Block floor;

        Pond() { super(null, null, null, null, false); }

        @Override protected IChunkProvider createChunkProvider() { return null; }
        @Override protected boolean isChunkLoaded(int x, int z, boolean allowEmpty) { return true; }
        @Override public IBlockState getBlockState(BlockPos pos) { return (pos.getY() >= 64 ? Blocks.AIR : frozen.contains(pos) ? Blocks.FROSTED_ICE : floor).getDefaultState(); }
        @Override public boolean setBlockState(BlockPos pos, IBlockState state) { return frozen.add(pos.toImmutable()); }
        @Override public boolean mayPlace(Block block, BlockPos pos, boolean skipCollision, EnumFacing side, Entity placer) { return true; }
        @Override public void scheduleUpdate(BlockPos pos, Block block, int delay) { }

    }

    private static class Wearer extends FakePlayer {

        ItemStack worn, held = ItemStack.EMPTY;
        AttributeMap attributes;

        Wearer() { super(null, null); }

        @Override public ItemStack getItemStackFromSlot(EntityEquipmentSlot slot) { return worn; }
        @Override public ItemStack getHeldItemMainhand() { return held; }
        @Override public ItemStack getHeldItemOffhand() { return ItemStack.EMPTY; }
        @Override public IAttributeInstance getEntityAttribute(IAttribute attribute) { return attributes.getAttributeInstance(attribute); }
        @Override public Random getRNG() { return new Random(1); }

    }

    private static ItemStack boots(ModuleType type, int units) {
        ItemStack boots = new ItemStack(new ItemMekaSuitArmor(EntityEquipmentSlot.FEET));
        ModuleContainer modules = ModuleContainer.fromStack(boots, ModuleTarget.BOOTS);
        modules.install(type, units);
        modules.save(boots);
        ((IEnergizedItem) boots.getItem()).setEnergy(boots, ((IEnergizedItem) boots.getItem()).getMaxEnergy(boots));
        return boots;
    }

    private static double energy(ItemStack stack) {
        return ((IEnergizedItem) stack.getItem()).getEnergy(stack);
    }

    private static void checkEnchantingUnits() throws Exception {
        MekanismTweaks.maxFortune = MekanismTweaks.maxFrostWalker = MekanismTweaks.maxSoulSurfer = MekanismTweaks.maxSneaking = 16;
        MekanismTweaks.enchantingModuleXPEnergyCalc = true;
        MekanismTweaks.energyPerXp = 400;
        check("Fortune III takes 4 times the experience of level 33 for each of 3 units", ModuleEffect.enchantingEnergy(Enchantments.FORTUNE, 3) == 3 * 4 * 400 * 1758);

        Field theUnsafe = Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        Unsafe unsafe = (Unsafe) theUnsafe.get(null);
        Pond pond = (Pond) unsafe.allocateInstance(Pond.class);
        pond.frozen = new HashSet<>();
        pond.floor = Blocks.WATER;
        Wearer player = (Wearer) unsafe.allocateInstance(Wearer.class);
        player.world = pond;
        player.onGround = true;
        player.capabilities = new PlayerCapabilities();
        player.attributes = new AttributeMap();
        player.attributes.registerAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.1);
        place(player, 0.5);

        for (int units : new int[]{1, 2}) {
            ItemStack boots = player.worn = boots(MekaSuitModules.FROST_WALKER_UNIT, units);
            MekaSuitMobilityHelper.synchronizeMovementEnchantments(ItemStack.EMPTY, boots);
            double before = energy(boots), step = 0.04 * ModuleEffect.enchantingEnergy(Enchantments.FROST_WALKER, units);
            pond.frozen.clear();
            EnchantmentFrostWalker.freezeNearby(player, pond, new BlockPos(player), units);
            check(units + " Frost Walker Units freeze " + pond.frozen.size() + " for " + step + " J", pond.frozen.size() == (units == 1 ? 25 : 45) && Math.abs(before - energy(boots) - step) < 1);
        }
        ItemStack ordinaryBoots = new ItemStack(Items.DIAMOND_BOOTS), ordinaryPants = new ItemStack(Items.DIAMOND_LEGGINGS);
        ordinaryBoots.addEnchantment(Enchantments.FROST_WALKER, 2);
        ordinaryPants.addEnchantment(Enchantments.DEPTH_STRIDER, 3);
        MekaSuitMobilityHelper.synchronizeMovementEnchantments(ordinaryPants, ordinaryBoots);
        check("Ordinary boots and leggings keep their Frost Walker and Depth Strider", EnchantmentHelper.getEnchantmentLevel(Enchantments.FROST_WALKER, ordinaryBoots) == 2
                && EnchantmentHelper.getEnchantmentLevel(Enchantments.DEPTH_STRIDER, ordinaryPants) == 3);
        player.worn = boots(MekaSuitModules.FROST_WALKER_UNIT, 16);
        check("16 Frost Walker Units are installed", EnchantingUnits.frostWalker(player.worn) == 16);

        pond.floor = Blocks.SOUL_SAND;
        pond.frozen.clear();
        ItemStack boots = player.worn = boots(MekaSuitModules.SOUL_SURFER_UNIT, 3);
        double step = 0.04 * 3 * 8 * 400 * LevelExperience.to(30), before = energy(boots);
        for (int tick = 0; tick < 5; tick++) ModuleEffect.surf(player, boots, 3);
        double speed = player.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue();
        check("3 Soul Surfer Units are 1.615 times as fast (" + speed / 0.1 + ") for one block's " + (before - energy(boots)) + " J", Math.abs(speed / 0.1 - 1.615) < 1e-6 && Math.abs(before - energy(boots) - step) < 1);
        place(player, 1.5);
        ModuleEffect.surf(player, boots, 3);
        check("The next block takes as much", Math.abs(before - energy(boots) - 2 * step) < 1);
        player.motionX = 1;
        Blocks.SOUL_SAND.onEntityCollision(pond, BlockPos.ORIGIN, Blocks.SOUL_SAND.getDefaultState(), player);
        check("Soul sand does not slow the surfing", player.motionX == 1);
        ((IEnergizedItem) boots.getItem()).setEnergy(boots, step / 2);
        place(player, 2.5);
        ModuleEffect.surf(player, boots, 3);
        Blocks.SOUL_SAND.onEntityCollision(pond, BlockPos.ORIGIN, Blocks.SOUL_SAND.getDefaultState(), player);
        check("Without the energy it does, and they are as fast as without the units", player.motionX == 0.4 && player.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue() == 0.1);

        ItemStack pants = new ItemStack(new ItemMekaSuitArmor(EntityEquipmentSlot.LEGS));
        ModuleContainer modules = ModuleContainer.fromStack(pants, ModuleTarget.PANTS);
        modules.install(MekaSuitModules.MOTORIZED_SERVO_UNIT, 8);
        modules.save(pants);
        check("8 Motorized Servo Units sneak at 1.5 without energy", Math.abs(MekaSuitMobilityHelper.getSneakSpeed(pants) - 1.5) < 1e-6);

        checkFortune(player);
        checkChargeDistribution(player);
        for (int dimension : new int[]{0, -1}) {
            WorldProvider provider = new WorldProvider() {

                @Override
                public DimensionType getDimensionType() {
                    return DimensionType.OVERWORLD;
                }

            };
            provider.setDimension(dimension);
            unsafe.putObject(pond, unsafe.objectFieldOffset(World.class.getField("provider")), provider);
            check("Dimension " + dimension + " is " + ModuleEffect.degreesAround(player) + " over 300 K", ModuleEffect.degreesAround(player) == (dimension == -1 ? 30 : 0));
        }
        pond.floor = Blocks.LAVA;
        player.setEntityBoundingBox(player.getEntityBoundingBox().offset(0, -1, 0));
        check("Lava is 1000 over it", ModuleEffect.degreesAround(player) == 1000);
    }

    /** The inventory charges 256 times as fast with 8 Energy Units in the MekaSuit. */
    private static void checkChargeDistribution(Wearer player) throws Exception {
        ItemStack body = new ItemStack(new ItemMekaSuitBodyarmor()), tool = new ItemStack(new ItemMekaTool());
        ModuleContainer modules = ModuleContainer.fromStack(tool, ModuleTarget.MEKA_TOOL);
        modules.install(MekaSuitModules.ENERGY_UNIT, 8);
        modules.save(tool);
        player.inventory = new InventoryPlayer(player);
        player.held = tool;
        Method charge = MekaSuitChargeDistributionHelper.class.getDeclaredMethod("chargeInventory", ItemStack.class, EntityPlayer.class);
        charge.setAccessible(true);
        for (int units : new int[]{0, 8}) {
            modules = ModuleContainer.fromStack(body, ModuleTarget.BODYARMOR);
            if (units > 0) modules.install(MekaSuitModules.ENERGY_UNIT, units);
            modules.save(body);
            ((IEnergizedItem) body.getItem()).setEnergy(body, 1E12);
            ((IEnergizedItem) tool.getItem()).setEnergy(tool, 0);
            double charged = (double) charge.invoke(null, body, player);
            check("With " + units + " Energy Units the inventory charges " + charged + " J a tick", charged == energy(tool) && charged == (double) MekaSuitConfig.suitInventoryChargeRate * (1 << units));
        }
    }

    /** Fortune takes its energy for each block, and leaves the book's alone without as much. */
    private static void checkFortune(EntityPlayer player) {
        ItemStack tool = new ItemStack(new ItemMekaTool());
        ModuleContainer modules = ModuleContainer.fromStack(tool, ModuleTarget.MEKA_TOOL);
        modules.install(MekaSuitModules.FORTUNE_UNIT, 3);
        modules.save(tool);
        double use = ModuleEffect.enchantingEnergy(Enchantments.FORTUNE, 3);
        ((IEnergizedItem) tool.getItem()).setEnergy(tool, 1.5 * use);
        int[] levels = new int[2];
        for (int i = 0; i < 2; i++) levels[i] = EnchantingUnits.payForFortune(player, tool, Enchantments.FORTUNE, 5);
        check("2 blocks drop with Fortune " + Arrays.toString(levels) + ", the last without the energy with the book's 2 levels alone", Arrays.equals(levels, new int[]{5, 2}) && Math.abs(energy(tool) - 0.5 * use) < 1);
        check("Without a tool nothing is paid", EnchantingUnits.payForFortune(null, null, Enchantments.FORTUNE, 3) == 3);
    }

    private static void place(EntityPlayer player, double x) {
        player.posX = x;
        player.posY = 64;
        player.posZ = 0.5;
        player.setEntityBoundingBox(new AxisAlignedBB(x - 0.3, 64, 0.2, x + 0.3, 65.8, 0.8));
    }

    private static void check(String message, boolean passed) {
        if (!passed) throw new AssertionError(message);
        System.out.println("ok   " + message);
    }

}
