// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.LevelExperience;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import mekanism.api.energy.IEnergyContainer;
import mekanism.common.MekanismModules;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.content.gear.mekafishrod.DefaultMekaFishHook;
import mekanism.common.content.gear.mekafishrod.IMekaFishHook;
import mekanism.common.item.ItemMekaFishingRod;
import mekanism.common.util.StorageUtils;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.PlayerCapabilities;
import net.minecraft.entity.projectile.EntityFishHook;
import net.minecraft.init.Blocks;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.profiler.Profiler;
import net.minecraft.stats.StatBase;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.loot.LootContext;
import net.minecraft.world.storage.loot.LootPool;
import net.minecraft.world.storage.loot.LootTable;
import net.minecraft.world.storage.loot.LootTableManager;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.FakePlayer;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;

/** Floats the Meka rod's hook on deep water by its own update, for each of Lure's shares of waits that are over at once. */
public class BaitBiteCheck extends Gear {

    private static final int SURFACE = 64, TICKS = 6000, ROD = 5000;
    private static LootTableManager loot;

    /** Gives a fish, a pearl, a bow and ink in turn, as the game's tables are not among the classes. */
    static class Loot extends LootTableManager {

        int turn;

        Loot() { super(null); }

        @Override
        public LootTable getLootTableFromLocation(ResourceLocation location) {
            return new LootTable(new LootPool[0]) {

                @Override
                public List<ItemStack> generateLootForPools(Random random, LootContext context) {
                    ItemStack[] stacks = {new ItemStack(Items.FISH), new ItemStack(Items.ENDER_PEARL), new ItemStack(Items.BOW), new ItemStack(Items.DYE, 10)};
                    return new ArrayList<>(Collections.singletonList(stacks[turn++ % stacks.length]));
                }

            };
        }

    }

    static class Lake extends WorldServer {

        boolean sky;
        int splashes;
        List<Entity> spawned;
        Hook shown;

        Lake() {
            super(null, null, null, 0, null);
        }

        @Override public IBlockState getBlockState(BlockPos pos) { return (pos.getY() < SURFACE ? Blocks.WATER : Blocks.AIR).getDefaultState(); }
        @Override public void setEntityState(Entity entity, byte state) { if (shown != null) shown.handleStatusUpdate(state); }
        @Override public boolean spawnEntity(Entity entity) { return spawned.add(entity); }
        @Override public LootTableManager getLootTableManager() { return loot; }
        @Override protected boolean isChunkLoaded(int x, int z, boolean allowEmpty) { return true; }
        @Override public void spawnParticle(EnumParticleTypes type, double x, double y, double z, double dx, double dy, double dz, int... arguments) { }
        @Override public boolean isRainingAt(BlockPos pos) { return false; }
        @Override public boolean canSeeSky(BlockPos pos) { return sky; }
        @Override public boolean isBlockLoaded(BlockPos pos, boolean allowEmpty) { return true; }
        @Override public boolean isAreaLoaded(BlockPos center, int radius, boolean allowEmpty) { return true; }
        @Override public boolean isAreaLoaded(BlockPos from, BlockPos to, boolean allowEmpty) { return true; }
        @Override public List<AxisAlignedBB> getCollisionBoxes(Entity entity, AxisAlignedBB box) { return Collections.emptyList(); }
        @Override public List<Entity> getEntitiesWithinAABBExcludingEntity(Entity entity, AxisAlignedBB box) { return Collections.emptyList(); }
        @Override public void spawnParticle(EnumParticleTypes type, double x, double y, double z, int count, double dx, double dy, double dz, double speed, int... arguments) { }
        @Override public void playSound(EntityPlayer player, double x, double y, double z, SoundEvent sound, SoundCategory category, float volume, float pitch) { splashes++; }

    }

    static class Hook extends EntityFishHook {

        final IMekaFishHook meka = new DefaultMekaFishHook();

        Hook(World world, EntityPlayer angler) {
            super(world, angler, 0.5, SURFACE, 0.5);
        }

        @Override public boolean hasCapability(Capability<?> capability, EnumFacing side) { return capability == Capabilities.MEKA_FISH_HOOK; }
        @Override @SuppressWarnings("unchecked") public <T> T getCapability(Capability<T> capability, EnumFacing side) { return (T) meka; }
        void setMeka(boolean isMeka) { if (isMeka) meka.setFish(); }

    }

    static class Angler extends FakePlayer {

        ItemStack rod;
        boolean pays;

        Angler() { super(null, null); }

        @Override public boolean isCreative() { return !pays; }
        @Override public ItemStack getHeldItemMainhand() { return rod; }
        @Override public ItemStack getHeldItem(EnumHand hand) { return rod; }
        @Override public void swingArm(EnumHand hand) { }
        @Override public float getLuck() { return 0; }
        @Override public void addStat(StatBase stat, int amount) { }
        @Override public ItemStack getHeldItemOffhand() { return ItemStack.EMPTY; }
        @Override public boolean isEntityAlive() { return true; }
        @Override public float getEyeHeight() { return 1.62F; }

    }

    private static class Fishing {

        double bitten, bitDeep, deepest, average, shownAverage, shownUnder;
        int bites, longestWait;

    }

    public static void main(String[] args) throws Exception {
        setUp();
        Constructor<Capability> capability = Capability.class.getDeclaredConstructor(String.class, Capability.IStorage.class, Callable.class);
        capability.setAccessible(true);
        loot = new Loot();
        Capabilities.MEKA_FISH_HOOK = capability.newInstance(IMekaFishHook.class.getName(), null, null);

        for (boolean sky : new boolean[]{true, false}) {
            String where = sky ? "" : " under a roof";
            Fishing plain = fish(false, 0, sky), some = fish(true, 3, sky), always = fish(true, 8, sky);
            check("A plain rod waits" + where + describe(plain), plain.bitten < 0.25 && plain.longestWait > 100);
            check("Lure 3 bites at once at times and waits at others" + where + describe(some), some.bitten > plain.bitten && some.bitten < 0.9 && some.longestWait > 50 && some.bites > plain.bites);
            check("Lure 8 is bitten in every tick" + where + describe(always), always.bitten == 1 && always.longestWait == 0);
            check(String.format("Lure 8 is held deeper than a plain rod's bites (%.2f) but does not go on sinking%s", plain.bitDeep, where), always.average > plain.bitDeep && always.deepest < 9);
            check(String.format("Clients see Lure 8 under water%s (%.2f deep on average, its top under in %.0f%% of ticks)", where, always.shownAverage, always.shownUnder * 100), always.shownAverage > 0.8 && always.shownUnder > 0.7);
        }
        checkMultiple();
        checkBaitEnergy();
        register(ROD, new ItemMekaFishingRod());
        for (int modules : new int[]{0, 5, 8, 16}) for (int level : new int[]{0, 3}) checkEnchanted(modules, level);
        MekanismTweaks.enableExtendedModule = false;
        ItemStack rod = rod(0, 3);
        check("Without the modules' extensions, Lure III adds on all the same", EnchantmentEffect.hookLure(rod) == 3);
        MekanismTweaks.enableExtendedModule = true;
        for (int lure : new int[]{0, 8}) for (float pitch : new float[]{25, 32, 38, 45, 60}) checkCast(lure, pitch);
        System.exit(fails == 0 ? 0 : 1);
    }

    /** The Bait takes as Lure of its level on the catch, and does nothing without as much. */
    private static void checkBaitEnergy() throws Exception {
        ItemMekaFishingRod item = new ItemMekaFishingRod();
        double expected = 8 * 4 * 400 * LevelExperience.to(15 + 7 * 9);
        for (boolean charged : new boolean[]{true, false}) {
            ItemStack rod = new ItemStack(item);
            for (int i = 0; i < 8; i++) item.addModule(rod, MekanismModules.ENERGY_UNIT);
            IEnergyContainer energy = StorageUtils.getEnergyContainer(rod, 0);
            energy.setEnergy(charged ? energy.getMaxEnergy() : expected - 1);
            Hook hook = hook(lake(true), true, 0, rod);
            ((Angler) hook.getAngler()).pays = true;
            ((EnchantmentEffect.BaitedHook) hook).nin$bait(8);
            Field catchable = EntityFishHook.class.getDeclaredField("ticksCatchable");
            catchable.setAccessible(true);
            int bitten = 0;
            for (int tick = 0; tick < 100; tick++) {
                hook.ticksExisted++;
                hook.onUpdate();
                if (catchable.getInt(hook) > 0) bitten++;
            }
            double before = energy.getEnergy();
            set(EntityFishHook.class, "ticksCatchable", hook, 10);
            hook.handleHookRetraction();
            check("8 Bait Modules " + (charged ? "with" : "without") + " the energy bite in " + bitten + " of 100 ticks and take " + (before - energy.getEnergy()) + " J on the catch",
                    charged ? bitten > 70 && Math.abs(before - energy.getEnergy() - expected) < 1 : bitten < 40 && before == energy.getEnergy());
        }
    }

    private static ItemStack rod(int modules, int level) {
        ItemMekaFishingRod item = (ItemMekaFishingRod) Item.getItemById(ROD);
        ItemStack rod = new ItemStack(item);
        for (int i = 0; i < modules; i++) {
            item.addModule(rod, MekanismModules.FISHING_SPEED_UNIT);
            item.addModule(rod, MekanismModules.FISHING_COLLECTING_UNIT);
        }
        if (level > 0) {
            rod.addEnchantment(Enchantments.LURE, level);
            rod.addEnchantment(Enchantments.LUCK_OF_THE_SEA, level);
        }
        return rod;
    }

    /** The rod's cast gives its hook the modules' and the enchantments' levels together. */
    private static void checkEnchanted(int modules, int level) throws Exception {
        Lake lake = lake(true);
        Angler angler = (Angler) unsafe.allocateInstance(Angler.class);
        angler.world = lake;
        angler.rod = rod(modules, level);
        angler.capabilities = new PlayerCapabilities();
        angler.capabilities.isCreativeMode = true;
        angler.rod.getItem().onItemRightClick(lake, angler, EnumHand.MAIN_HAND);
        Entity hook = lake.spawned.get(0);
        double speed = Math.sqrt(hook.motionX * hook.motionX + hook.motionY * hook.motionY + hook.motionZ * hook.motionZ);
        long lure = ((EnchantmentEffect.BaitedHook) hook).nin$lure();
        int vanilla = value(hook, "lureSpeed"), luck = value(hook, "luck");
        check(String.format("%d Bait and Collecting Modules with Lure and Luck of the Sea %d cast Lure %d and Luck %d at %.2f blocks/tick", modules, level, lure, luck, speed),
                lure == modules + level && vanilla == level && luck == modules + level && Math.abs(speed - Math.min(3.9, 1.1 * EnchantmentEffect.castSpeed(lure))) < 0.1);
    }

    private static int value(Entity hook, String name) throws Exception {
        return unsafe.getInt(hook, unsafe.objectFieldOffset(EntityFishHook.class.getDeclaredField(name)));
    }

    /** Ground up to 3 blocks before the angler, and water beyond. */
    static class Shore extends Lake {

        private static final AxisAlignedBB GROUND = new AxisAlignedBB(-99, SURFACE - 24, -99, 3, SURFACE, 99);

        @Override public IBlockState getBlockState(BlockPos pos) { return pos.getY() < SURFACE && pos.getX() < 3 ? Blocks.GRASS.getDefaultState() : super.getBlockState(pos); }
        @Override public List<AxisAlignedBB> getCollisionBoxes(Entity entity, AxisAlignedBB box) { return GROUND.intersects(box) ? Collections.singletonList(GROUND) : Collections.emptyList(); }

    }

    /** Clients show the hook where the server has it, wherever on the shore the angler looks. */
    private static void checkCast(int lure, float pitch) throws Exception {
        Hook hook = cast(false, lure, pitch), shown = cast(true, lure, pitch);
        for (int tick = 0; tick < 60; tick++) {
            hook.onUpdate();
            shown.onUpdate();
        }
        check(String.format("Lure %d cast at the ground %.1f away is %.1f away for the server and %.1f for clients", lure, 1.62 / Math.tan(Math.toRadians(pitch)), hook.posX, shown.posX),
                Math.abs(hook.posX - shown.posX) < 0.3 && hook.isInWater() == shown.isInWater());
    }

    private static Hook cast(boolean remote, int lure, float pitch) throws Exception {
        Lake shore = lake(Shore.class, true);
        set(World.class, "isRemote", shore, remote);
        Hook hook = hook(shore, true, lure, new ItemStack(Items.FISHING_ROD));
        double speed = Math.min(EnchantmentEffect.castSpeed(lure), 3.9);
        hook.setPosition(0.3, SURFACE + 1.62, 0);
        hook.motionX = Math.cos(Math.toRadians(pitch)) * speed;
        hook.motionY = -Math.sin(Math.toRadians(pitch)) * speed;
        hook.motionZ = 0;
        return hook;
    }

    /** What the Multiple Catching Module's units make of each item, and the experience of reeling them in. */
    private static void checkMultiple() throws Exception {
        int[] fish = new int[3], pearls = new int[3], units = {1, 32, 64};
        for (int i = 0; i < units.length; i++) {
            fish[i] = ModuleEffect.multipleCatches(new ItemStack(Items.FISH), units[i]);
            pearls[i] = ModuleEffect.multipleCatches(new ItemStack(Items.ENDER_PEARL), units[i]);
        }
        check("1, 32 and 64 units catch " + Arrays.toString(fish) + " fish and " + Arrays.toString(pearls) + " of what stacks to 16", Arrays.equals(fish, units) && Arrays.equals(pearls, new int[]{1, 8, 16}));
        check("An unstackable catch stays 1, and none is lost without the module", ModuleEffect.multipleCatches(new ItemStack(Items.BOW), 64) == 1 && ModuleEffect.multipleCatches(new ItemStack(Items.DYE, 10), 0) == 10);
        Items.FISH.setMaxStackSize(65536);
        check("64 units catch 64 fish where stacks hold 65536", ModuleEffect.multipleCatches(new ItemStack(Items.FISH), 64) == 64);
        Items.FISH.setMaxStackSize(64);

        ItemMekaFishingRod item = new ItemMekaFishingRod();
        for (int count : new int[]{0, 32, 64}) {
            ItemStack rod = new ItemStack(item);
            for (int i = 0; i < count; i++) item.addModule(rod, MekanismModules.FISHING_MULTIPLE_UNIT);
            int catches = 0, xp = 0;
            boolean exact = true;
            for (int cast = 0; cast < 200; cast++) {
                Lake lake = lake(true);
                lake.rand.setSeed(cast);
                Hook hook = hook(lake, true, 0, rod);
                set(Entity.class, "rand", hook, new Random(cast));
                set(EntityFishHook.class, "ticksCatchable", hook, 10);
                hook.handleHookRetraction();
                int castXp = lake.spawned.stream().filter(entity -> entity instanceof EntityXPOrb).mapToInt(entity -> ((EntityXPOrb) entity).xpValue).sum();
                for (Entity entity : lake.spawned) if (entity instanceof EntityItem) {
                    ItemStack caught = ((EntityItem) entity).getItem();
                    int single = caught.getItem() == Items.DYE ? 10 : 1, rolls = (caught.getCount() + single - 1) / single;
                    exact &= caught.getCount() == Math.max(single, (caught.getMaxStackSize() * count + 63) / 64) && castXp >= rolls && castXp <= 6 * rolls;
                    catches += rolls;
                }
                xp += castXp;
            }
            check(count + " units give each of " + catches + " catches its experience (" + (double) xp / catches + " each)", exact && catches >= 200 && Math.abs((double) xp / catches - 3.5) < 0.35);
        }
    }

    private static String describe(Fishing fishing) {
        return String.format(" (bitten %.0f%% of ticks, %d bites, longest wait %d, %.2f deep on average and %.2f at most)", fishing.bitten * 100, fishing.bites, fishing.longestWait, fishing.average, fishing.deepest);
    }

    private static Lake lake(boolean sky) throws Exception {
        return lake(Lake.class, sky);
    }

    private static Lake lake(Class<? extends Lake> type, boolean sky) throws Exception {
        Lake lake = (Lake) unsafe.allocateInstance(type);
        lake.sky = sky;
        lake.spawned = new ArrayList<>();
        set(World.class, "provider", lake, new WorldProviderSurface());
        set(World.class, "profiler", lake, new Profiler());
        set(World.class, "rand", lake, new Random(5));
        return lake;
    }

    private static Hook hook(Lake lake, boolean meka, int lure, ItemStack rod) throws Exception {
        Angler angler = (Angler) unsafe.allocateInstance(Angler.class);
        angler.posX = 5;
        angler.posY = SURFACE;
        angler.world = lake;
        angler.rod = rod;
        Hook hook = new Hook(lake, angler);
        set(Entity.class, "rand", hook, new Random(9));
        hook.setMeka(meka);
        hook.setLureSpeed(lure);
        return hook;
    }

    private static Fishing fish(boolean meka, int lure, boolean sky) throws Exception {
        Lake lake = lake(sky);
        Hook hook = hook(lake, meka, lure, new ItemStack(Items.FISHING_ROD));
        Field catchable = EntityFishHook.class.getDeclaredField("ticksCatchable");
        catchable.setAccessible(true);
        Lake client = lake(sky);
        set(World.class, "isRemote", client, true);
        Hook shown = lake.shown = hook(client, meka, lure, new ItemStack(Items.FISHING_ROD));
        set(Entity.class, "rand", shown, new Random(11));

        for (int tick = 0; tick < 20 && catchable.getInt(hook) <= 0; tick++) hook.onUpdate(); // Lands.
        lake.splashes = 0;
        Fishing fishing = new Fishing();
        int wait = 0;
        for (int tick = 0; tick < TICKS; tick++) {
            hook.ticksExisted++;
            hook.onUpdate();
            if (tick % 5 == 0) { // As the tracker sends.
                shown.motionX = hook.motionX;
                shown.motionY = hook.motionY;
                shown.motionZ = hook.motionZ;
            }
            shown.ticksExisted++;
            shown.onUpdate();
            fishing.shownAverage += (SURFACE - shown.posY) / TICKS;
            if (shown.posY + shown.height < SURFACE - 1 / 9D) fishing.shownUnder += 1D / TICKS;
            boolean bitten = catchable.getInt(hook) > 0;
            if (bitten) {
                fishing.bitten += 1D / TICKS;
                fishing.bitDeep += SURFACE - hook.posY;
            }
            wait = bitten ? 0 : wait + 1;
            fishing.longestWait = Math.max(fishing.longestWait, wait);
            fishing.average += (SURFACE - hook.posY) / TICKS;
            fishing.deepest = Math.max(fishing.deepest, SURFACE - hook.posY);
        }
        fishing.bitDeep /= fishing.bitten * TICKS;
        fishing.bitten = Math.round(fishing.bitten * TICKS) / (double) TICKS;
        fishing.bites = lake.splashes;
        return fishing;
    }

}
