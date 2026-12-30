import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.ModPresence;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerParticles;
import dev.felnull.mekanismtweaks.misc.BlockInfo;
import dev.felnull.mekanismtweaks.misc.GabaAna;
import dev.felnull.mekanismtweaks.misc.GabaAna.Search;
import dev.felnull.mekanismtweaks.misc.GabaAna.Search.Candidate;
import dev.felnull.mekanismtweaks.misc.mixin.BlockSilkTouchDrop;
import mekanism.api.Coord4D;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBed;
import net.minecraft.block.BlockColored;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockDirt;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockOldLeaf;
import net.minecraft.block.BlockTallGrass;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.common.IShearable;
import net.minecraftforge.fml.relauncher.FMLInjectionData;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.registries.GameData;
import sun.misc.Unsafe;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** What GabaAna compares blocks by (BlockInfo), on a world with no chunks, made without its constructor. */
public class GabaAnaCheck {

    static final BlockPos A = new BlockPos(0, 64, 0), B = new BlockPos(5, 64, 0);
    static int fails;
    static Unsafe unsafe;

    public static class TestWorld extends World {

        static final Map<BlockPos, IBlockState> BLOCKS = new HashMap<>();

        TestWorld() {
            super(null, null, null, null, false);
        }

        @Override
        public IBlockState getBlockState(BlockPos pos) {
            return BLOCKS.getOrDefault(pos, Blocks.AIR.getDefaultState());
        }

        @Override
        protected IChunkProvider createChunkProvider() {
            return null;
        }

        @Override
        protected boolean isChunkLoaded(int x, int z, boolean allowEmpty) {
            return true;
        }

    }

    /** Like Twilight Forest's roots: its variants drop different items, damageDropped left at 0. Counts what the inherited getDrops asks. */
    static class Roots extends Block {

        static final PropertyBool LIVE = PropertyBool.create("live");
        int calls;

        Roots() {
            super(Material.WOOD);
        }

        @Override
        protected BlockStateContainer createBlockState() {
            return new BlockStateContainer(this, LIVE);
        }

        @Override
        public IBlockState getStateFromMeta(int meta) {
            return getDefaultState().withProperty(LIVE, meta == 1);
        }

        @Override
        public int getMetaFromState(IBlockState state) {
            return state.getValue(LIVE) ? 1 : 0;
        }

        @Override
        public Item getItemDropped(IBlockState state, Random rand, int fortune) {
            calls++;
            return state.getValue(LIVE) ? Items.DIAMOND : Items.STICK;
        }

    }

    /** Roots whose own getDrops reads only the state, which the search keeps by state. */
    static class StateRoots extends Roots {

        @Override
        public void getDrops(NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
            calls++;
            drops.add(new ItemStack(state.getValue(LIVE) ? Items.DIAMOND : Items.STICK));
        }

    }

    /** Roots whose getDrops reads the coordinate. */
    static class PositionalRoots extends Roots {

        @Override
        public void getDrops(NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
            drops.add(new ItemStack(pos.getX() == 0 ? Items.STICK : Items.DIAMOND));
        }

    }

    static void initMinecraft() throws Exception {
        Launch.minecraftHome = Files.createTempDirectory("mekanismtweaks-devtest").toFile();
        Field home = FMLInjectionData.class.getDeclaredField("minecraftHome");
        home.setAccessible(true);
        home.set(null, Launch.minecraftHome);
        Field theUnsafe = Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        unsafe = (Unsafe) theUnsafe.get(null);
        Field mods = ModPresence.class.getDeclaredField("mods"); // No other mods, as MixinPlugin asks.
        mods.setAccessible(true);
        mods.set(null, new HashSet<>());
        Bootstrap.register();
        MekanismTweaks.enableGabaAna = true;
    }

    public static void main(String[] args) throws Exception {
        initMinecraft();
        IBlockState gravel = Blocks.GRAVEL.getDefaultState(), glass = Blocks.GLASS.getDefaultState();

        boolean always = true;
        for (long seed = 0; seed < 200; seed++) always &= drops(new Random(seed)).harvest(gravel, A).getItem() == Item.getItemFromBlock(Blocks.GRAVEL);
        check("gravel drops gravel whatever world.rand is", always);
        Random used = new Random(42), untouched = new Random(42);
        used.nextGaussian();
        untouched.nextGaussian();
        drops(used).harvest(gravel, A);
        check("world.rand goes on as if not called", used.nextGaussian() == untouched.nextGaussian() && used.nextLong() == untouched.nextLong());
        IBlockState grass = Blocks.TALLGRASS.getDefaultState().withProperty(BlockTallGrass.TYPE, BlockTallGrass.EnumType.GRASS);
        Field blockRandomField = Block.class.getDeclaredField("RANDOM");
        blockRandomField.setAccessible(true);
        Random blockRandom = (Random) blockRandomField.get(null);
        always = true;
        for (long seed = 0; seed < 200; seed++) {
            blockRandom.setSeed(seed);
            always &= drops(new Random()).harvest(grass, A).isEmpty(); // Block.RANDOM's first nextInt(8) from seed 1 is 5: no seeds.
        }
        check("grass drops the same whatever Block.RANDOM is", always);
        blockRandom.setSeed(42);
        drops(new Random()).harvest(grass, A);
        check("Block.RANDOM goes on as if not called", blockRandom.nextLong() == new Random(42).nextLong());

        Roots roots = new Roots(), positional = new PositionalRoots();
        BlockInfo drops = drops(new Random());
        ItemStack plain = drops.harvest(roots.getStateFromMeta(0), A);
        check("roots' variants differ", !BlockInfo.sameDrop(plain, drops.harvest(roots.getStateFromMeta(1), B)));
        check("roots' same variant matches", BlockInfo.sameDrop(plain, drops.harvest(roots.getStateFromMeta(0), B)));
        check("an inherited getDrops runs once a state (" + roots.calls + " calls for 3 harvests of 2 states)", roots.calls == 2);
        Roots stateRoots = new StateRoots();
        drops.harvest(stateRoots.getDefaultState(), A);
        drops.harvest(stateRoots.getDefaultState(), B);
        check("an overridden getDrops reading only the state runs once a state (" + stateRoots.calls + " calls for 2 harvests)", stateRoots.calls == 1);
        check("an overridden getDrops reading the coordinate runs at each coordinate", !BlockInfo.sameDrop(drops.harvest(positional.getDefaultState(), A), drops.harvest(positional.getDefaultState(), B)));

        check("sneaking, nothing matches nothing", drops.harvest(glass, A).isEmpty() && BlockInfo.sameDrop(ItemStack.EMPTY, drops.harvest(glass, B)));
        ItemStack glassPick = new ItemStack(Blocks.GLASS), gravelPick = new ItemStack(Blocks.GRAVEL);
        Sample silkGlass = new Sample(Items.AIR, glassPick, null, true);
        check("extended, nothing does not match nothing",
                !drops.matches(drops.describe(silkGlass.getDefaultState(), A, glassPick), drops.describe(silkGlass.getDefaultState(), B, glassPick)));
        check("extended, gravel matches gravel", drops.matches(drops.describe(gravel, A, gravelPick), drops.describe(gravel, B, gravelPick)));

        BlockInfo code = drops(new Random());
        check("wool's map color reads only the state", reads(code, BlockColored.class, "color"));
        check("a bed's map color reads its position", !reads(code, BlockBed.class, "color"));
        check("a bed's Pick Block reads its position", !reads(code, BlockBed.class, "pick"));
        check("dirt's Pick Block reads only the state", reads(code, BlockDirt.class, "pick"));
        check("crops' drops read their position", !reads(code, BlockCrops.class, "drops"));

        IBlockState fern = grass.withProperty(BlockTallGrass.TYPE, BlockTallGrass.EnumType.FERN), flower = Blocks.YELLOW_FLOWER.getDefaultState();
        BlockPos c = new BlockPos(9, 64, 0);
        TestWorld.BLOCKS.put(A, grass);
        TestWorld.BLOCKS.put(B, fern);
        TestWorld.BLOCKS.put(c, flower);
        BlockInfo shears = drops(new Random(), new ItemStack(Items.SHEARS)), pickaxe = drops(new Random());
        BlockInfo.Result shornGrass = shears.describe(grass, A, new ItemStack(Blocks.TALLGRASS, 1, 1));
        check("shears: grass connects to fern", shears.canConnect(shornGrass, shears.describe(fern, B, new ItemStack(Blocks.TALLGRASS, 1, 2))));
        check("shears: grass is cut off from a flower", !shears.canConnect(shornGrass, shears.describe(flower, c, new ItemStack(Blocks.YELLOW_FLOWER))));
        check("pickaxe: grass connects to a flower", pickaxe.canConnect(pickaxe.describe(grass, A, new ItemStack(Blocks.TALLGRASS, 1, 1)),
                pickaxe.describe(flower, c, new ItemStack(Blocks.YELLOW_FLOWER))));

        harvestRules();
        oreNames();
        pickVariants();
        twilightLogs();
        families();
        System.exit(fails == 0 ? 0 : 1);
    }

    /** A block whose normal, Silk Touch and shorn harvests are given, the last two only where not null. */
    static class Sample extends Block implements BlockSilkTouchDrop, IShearable {

        final Item normal;
        final ItemStack silk, shorn;

        Sample(Item normal, ItemStack silk, ItemStack shorn, boolean full) {
            this(Material.GROUND, normal, silk, shorn, full);
        }

        Sample(Material material, Item normal, ItemStack silk, ItemStack shorn, boolean full) {
            super(material);
            this.normal = normal;
            this.silk = silk;
            this.shorn = shorn;
            fullBlock = full; // What isFullBlock answers, which Block sets in its constructor.
        }

        @Override
        public Item getItemDropped(IBlockState state, Random random, int fortune) {
            return normal;
        }

        @Override
        public boolean canSilkHarvest(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
            return silk != null;
        }

        @Override
        public ItemStack nin$getSilkTouchDrop(IBlockState state) {
            return silk;
        }

        @Override
        public boolean isShearable(ItemStack stack, IBlockAccess world, BlockPos pos) {
            return shorn != null;
        }

        @Override
        public List<ItemStack> onSheared(ItemStack stack, IBlockAccess world, BlockPos pos, int fortune) {
            return Collections.singletonList(shorn);
        }

    }

    static class TileLog extends Sample {

        static final PropertyBool NODE = PropertyBool.create("node");

        TileLog(Item log) {
            super(log, null, null, true);
        }

        @Override
        protected BlockStateContainer createBlockState() {
            return new BlockStateContainer(this, NODE);
        }

        @Override
        public boolean hasTileEntity(IBlockState state) {
            return state.getValue(NODE);
        }

    }

    /** Which harvests an extended vein keeps apart, both ways, and which drops it matches, from Codex's HarvestRulesCheck. */
    static void harvestRules() throws Exception {
        Item dirt = Item.getItemFromBlock(Blocks.DIRT);
        ItemStack dirtStack = new ItemStack(dirt), grassStack = new ItemStack(Blocks.GRASS);
        Sample earth = new Sample(dirt, null, null, true), farmland = new Sample(dirt, null, null, false), silky = new Sample(dirt, grassStack, null, true);
        Sample shorn = new Sample(dirt, null, grassStack, true), flat = new Sample(dirt, null, null, false), none = new Sample(Items.AIR, null, null, false);
        Sample crop = new Sample(Items.WHEAT, null, null, false);
        Sample noDropPlant = new Sample(Material.PLANTS, Items.AIR, null, null, false);
        Sample silkOnly = new Sample(Items.AIR, grassStack, null, false), shearsOnly = new Sample(Items.AIR, null, grassStack, false);
        ItemStack silkTool = new ItemStack(Items.DIAMOND_PICKAXE);
        silkTool.addEnchantment(Enchantments.SILK_TOUCH, 1);
        BlockInfo ordinary = drops(new Random()), silkTouch = drops(new Random(), silkTool), shears = drops(new Random(), new ItemStack(Items.SHEARS));
        boolean apart = true, crops = true, empty = true, unobtainableEmpty = true, plants = true;
        for (BlockInfo info : new BlockInfo[]{ordinary, silkTouch, shears}) {
            BlockInfo.Result collectible = describe(info, earth, dirtStack), unobtainable = describe(info, farmland, grassStack);
            apart &= !info.canConnect(collectible, unobtainable) && !info.canConnect(unobtainable, collectible);
            crops &= info.canConnect(collectible, describe(info, crop, grassStack));
            BlockInfo.Result noDrop = describe(info, none, ItemStack.EMPTY);
            unobtainableEmpty &= !info.canConnect(collectible, noDrop) && !info.canConnect(noDrop, collectible);
            BlockInfo.Result plant = describe(info, noDropPlant, ItemStack.EMPTY);
            plants &= info.canConnect(collectible, plant) && info.canConnect(plant, collectible);
            empty &= !info.matches(noDrop, noDrop);
        }
        check("rules: unobtainable blocks are kept apart both ways", apart);
        check("rules: crops are collectible", crops);
        check("rules: a solid block with no drop from any harvest is isolated both ways", unobtainableEmpty);
        check("rules: a non-solid plant with no drop can connect both ways", plants);
        check("rules: blocks only recovered by Silk Touch or shears are collectible",
                ordinary.canConnect(describe(ordinary, earth, dirtStack), describe(ordinary, silkOnly, grassStack))
                        && ordinary.canConnect(describe(ordinary, earth, dirtStack), describe(ordinary, shearsOnly, grassStack)));
        check("rules: nothing does not match nothing", empty);
        check("rules: a normal harvest allows either special harvest", ordinary.canConnect(describe(ordinary, silky, grassStack), describe(ordinary, earth, dirtStack))
                && ordinary.canConnect(describe(ordinary, shorn, grassStack), describe(ordinary, earth, dirtStack)));
        check("rules: Silk Touch and shears keep apart only their own special harvests",
                !silkTouch.canConnect(describe(silkTouch, silky, grassStack), describe(silkTouch, shorn, grassStack))
                        && silkTouch.canConnect(describe(silkTouch, shorn, grassStack), describe(silkTouch, earth, dirtStack))
                        && !shears.canConnect(describe(shears, shorn, grassStack), describe(shears, silky, grassStack))
                        && shears.canConnect(describe(shears, silky, grassStack), describe(shears, earth, dirtStack)));
        check("rules: drops match as actually harvested", ordinary.matches(describe(ordinary, silky, grassStack), describe(ordinary, shorn, grassStack))
                && !silkTouch.matches(describe(silkTouch, silky, grassStack), describe(silkTouch, shorn, grassStack))
                && !shears.matches(describe(shears, silky, grassStack), describe(shears, shorn, grassStack)));
        check("rules: drops match only between full blocks or between others", !ordinary.matches(describe(ordinary, earth, dirtStack), describe(ordinary, flat, dirtStack)));
        BlockInfo vein = drops(new Random(), silkTool, true, false);
        BlockInfo.Placed dirtBlock = new BlockInfo.Placed(A, earth.getDefaultState(), dirtStack, 1);
        BlockInfo.Placed farmlandBlock = new BlockInfo.Placed(B, farmland.getDefaultState(), grassStack, 1);
        BlockInfo.Placed grassBlock = new BlockInfo.Placed(B, silky.getDefaultState(), grassStack, 1);
        check("rules: Vein uses only the dictionary even across harvest boundaries",
                vein.links(dirtBlock, farmlandBlock, true) && vein.links(farmlandBlock, dirtBlock, true)
                        && vein.links(dirtBlock, grassBlock, true) && vein.links(grassBlock, dirtBlock, true)
                        && !vein.links(dirtBlock, grassBlock, false));
        check("rules: Extended Vein separates both kinds of harvest boundaries even when the dictionary matches",
                !silkTouch.links(dirtBlock, farmlandBlock, true) && !silkTouch.links(farmlandBlock, dirtBlock, true)
                        && !silkTouch.links(dirtBlock, grassBlock, true) && !silkTouch.links(grassBlock, dirtBlock, true));
        ItemStack firstOre = new ItemStack(Items.BOWL), secondOre = new ItemStack(Items.BRICK);
        OreDictionary.registerOre("oreHarvestTest", firstOre);
        OreDictionary.registerOre("oreHarvestTest", secondOre);
        ItemStack log = new ItemStack(Blocks.LOG);
        TileLog wood = new TileLog(log.getItem());
        IBlockState plain = wood.getDefaultState().withProperty(TileLog.NODE, false);
        IBlockState node = plain.withProperty(TileLog.NODE, true);
        BlockInfo.Placed plainLog = new BlockInfo.Placed(A, plain, log, 1);
        BlockInfo.Placed nodeLog = new BlockInfo.Placed(B, node, log, 1);
        check("rules: tile-entity state stays separate even with the same block, pick and drop",
                !ordinary.links(plainLog, nodeLog, false) && !ordinary.links(nodeLog, plainLog, true)
                        && ordinary.links(nodeLog, new BlockInfo.Placed(A, node, log, 1), false));
        for (boolean partial : new boolean[]{false, true}) {
            Search<BlockInfo.Placed> extended = search(true, partial, false);
            check("rules: Vein matches in Extended mode pass both harvest boundaries with partial matching " + partial,
                    connects(extended, firstOre, dirtBlock, secondOre, farmlandBlock, silkTouch::links)
                            && connects(extended, secondOre, farmlandBlock, firstOre, dirtBlock, silkTouch::links)
                            && connects(extended, firstOre, dirtBlock, secondOre, grassBlock, silkTouch::links)
                            && connects(extended, secondOre, grassBlock, firstOre, dirtBlock, silkTouch::links));
            check("rules: Vein matches also pass the tile-entity boundary with partial matching " + partial,
                    connects(extended, firstOre, plainLog, secondOre, nodeLog, ordinary::links)
                            && connects(extended, secondOre, nodeLog, firstOre, plainLog, ordinary::links));
        }
        ItemStack firstOther = new ItemStack(Items.COOKIE), secondOther = new ItemStack(Items.PUMPKIN_PIE);
        OreDictionary.registerOre("testHarvestGroup", firstOther);
        OreDictionary.registerOre("testHarvestGroup", secondOther);
        Search<BlockInfo.Placed> extended = search(true, true, false);
        check("rules: Extended-only dictionary matches respect the harvest boundaries",
                !connects(extended, firstOther, dirtBlock, secondOther, farmlandBlock, silkTouch::links)
                        && !connects(extended, secondOther, grassBlock, firstOther, dirtBlock, silkTouch::links));
        check("rules: Vein keeps Silk Touch drops with GabaAnaExpansion enabled",
                BlockInfo.sameDrop(grassStack, vein.harvest(silky.getDefaultState(), A)));
        BlockInfo expansion = drops(new Random(), silkTool, true, true);
        check("rules: GabaAnaExpansion lifts the protections and the shape", expansion.canConnect(describe(expansion, silky, grassStack), describe(expansion, farmland, grassStack))
                && expansion.matches(describe(expansion, silky, grassStack), describe(expansion, farmland, grassStack))
                && !expansion.matches(describe(expansion, none, ItemStack.EMPTY), describe(expansion, none, ItemStack.EMPTY)));
        check("rules: GabaAnaExpansion lifts the tile-entity boundary", expansion.links(plainLog, nodeLog, false));
        BlockInfo.Result collectible = describe(ordinary, earth, dirtStack);
        IBlockState tallGrass = Blocks.TALLGRASS.getDefaultState().withProperty(BlockTallGrass.TYPE, BlockTallGrass.EnumType.GRASS);
        IBlockState doubleGrass = Blocks.DOUBLE_PLANT.getDefaultState().withProperty(BlockDoublePlant.VARIANT, BlockDoublePlant.EnumPlantType.GRASS);
        TestWorld.BLOCKS.put(A, tallGrass);
        TestWorld.BLOCKS.put(B, doubleGrass);
        check("rules: vanilla wheat and grasses are collectible", ordinary.canConnect(collectible, ordinary.describe(Blocks.WHEAT.getDefaultState(), A, new ItemStack(Items.WHEAT_SEEDS)))
                && ordinary.canConnect(collectible, ordinary.describe(tallGrass, A, new ItemStack(Blocks.TALLGRASS, 1, 1)))
                && ordinary.canConnect(collectible, ordinary.describe(doubleGrass, B, new ItemStack(Blocks.DOUBLE_PLANT, 1, 2))));
        TestWorld.BLOCKS.remove(A);
        TestWorld.BLOCKS.remove(B);
        IBlockState upperDoor = Blocks.OAK_DOOR.getDefaultState().withProperty(BlockDoor.HALF, BlockDoor.EnumDoorHalf.UPPER);
        BlockInfo.Placed piston = new BlockInfo.Placed(A, Blocks.PISTON.getDefaultState(), new ItemStack(Blocks.PISTON), 0.5F);
        BlockInfo.Placed head = new BlockInfo.Placed(B, Blocks.PISTON_HEAD.getDefaultState(), new ItemStack(Blocks.PISTON), 0.5F);
        check("rules: piston heads do not link to pistons through their class family",
                !ordinary.links(piston, head, false) && !ordinary.links(head, piston, false));
        check("rules: spawners and the top half of doors are unobtainable",
                !ordinary.canConnect(collectible, describe(ordinary, Blocks.MOB_SPAWNER, ItemStack.EMPTY))
                        && !ordinary.canConnect(collectible, ordinary.describe(upperDoor, A, new ItemStack(Items.OAK_DOOR))));
        IBlockState grassPath = Blocks.GRASS_PATH.getDefaultState();
        check("rules: vanilla grass paths are isolated",
                !ordinary.canConnect(collectible, ordinary.describe(grassPath, A, ordinary.pick(grassPath, A))));
        BlockInfo.Result farmlandDrop = describe(ordinary, Blocks.FARMLAND, dirtStack);
        BlockInfo.Result furnaceDrop = describe(ordinary, Blocks.FURNACE, dirtStack);
        check("rules: the registered block item takes precedence over Pick Block",
                !ordinary.canConnect(collectible, farmlandDrop) && !ordinary.canConnect(farmlandDrop, collectible)
                        && ordinary.canConnect(collectible, furnaceDrop));
    }

    static BlockInfo.Result describe(BlockInfo info, Block block, ItemStack pick) {
        return info.describe(block.getDefaultState(), A, pick);
    }

    /** Which Ore Dictionary names link, from Codex's VeinRulesCheck. */
    static void oreNames() throws Exception {
        ItemStack blockSalt = new ItemStack(Items.FEATHER), oreSalt = new ItemStack(Items.STRING), oreIron = new ItemStack(Items.FLINT);
        ItemStack denseoreIron = new ItemStack(Items.LEATHER), denseOreIron = new ItemStack(Items.COMPASS);
        ItemStack oreAndesiteCopper = new ItemStack(Items.PAPER);
        OreDictionary.registerOre("blockSalt", blockSalt);
        OreDictionary.registerOre("oreSalt", oreSalt);
        OreDictionary.registerOre("oreIron", oreIron);
        OreDictionary.registerOre("denseoreIron", denseoreIron);
        OreDictionary.registerOre("denseOreIron", denseOreIron);
        OreDictionary.registerOre("oreAndesiteCopper", oreAndesiteCopper);
        boolean salt = true, dense = true, expansionOnlyExtended = true;
        for (boolean mode : new boolean[]{false, true}) {
            Search<Void> vein = search(mode, true, false), expansion = search(mode, true, true);
            salt &= !links(vein, blockSalt, oreSalt) && !links(vein, oreSalt, blockSalt);
            dense &= links(vein, oreIron, denseoreIron) && links(vein, denseoreIron, oreIron) && links(vein, oreIron, denseOreIron);
            expansionOnlyExtended &= links(expansion, blockSalt, oreSalt) == mode && links(expansion, oreSalt, blockSalt) == mode;
        }
        check("ore names: salt does not link ore and block", salt);
        check("ore names: ore links both dense spellings", dense);
        Search<Void> vein = search(false, true, false);
        check("ore names: Vein links andesite ores and ordinary ores both ways",
                links(vein, oreIron, oreAndesiteCopper) && links(vein, oreAndesiteCopper, oreIron));
        check("ore names: GabaAnaExpansion links salt both ways only in Extended mode", expansionOnlyExtended);
        check("ore names: exact names keep dense and ordinary ore apart", !links(search(false, false, false), oreIron, denseoreIron));
        OreDictionary.registerOre("cobblestone", Blocks.MOSSY_COBBLESTONE);
        check("ore names: cobblestone links mossy cobblestone", links(search(true, true, false), new ItemStack(Blocks.COBBLESTONE), new ItemStack(Blocks.MOSSY_COBBLESTONE)));
    }

    /** A client's settings; Meka-Tool's, which only some versions have, are off. */
    static GabaAna settings(boolean vein, boolean expansion, boolean depthFirst) throws ReflectiveOperationException {
        Constructor<?> constructor = GabaAna.class.getDeclaredConstructors()[0];
        constructor.setAccessible(true);
        Object[] values = {true, vein, expansion, depthFirst, true, AtomicDisassemblerParticles.DEFAULT_LIMIT, false, false, false, 0D};
        return (GabaAna) constructor.newInstance(Arrays.copyOf(values, constructor.getParameterCount()));
    }

    static <T> Search<T> search(boolean extended, boolean vein, boolean expansion) throws Exception {
        World world = (World) unsafe.allocateInstance(TestWorld.class);
        return new Search<>(new Coord4D(0, 0, 0, 0), new HashSet<>(), 128, settings(vein, expansion, true), extended, 0, world);
    }

    static void pickVariants() throws Exception {
        BlockInfo info = drops(new Random());
        IBlockState stone = Blocks.STONE.getStateFromMeta(0), granite = Blocks.STONE.getStateFromMeta(1);
        ItemStack stonePick = info.pick(stone, A), granitePick = info.pick(granite, A);
        check("Pick Block caches stone by state without losing granite's metadata", stonePick == info.pick(stone, B)
                && stonePick.getMetadata() == 0 && granitePick.getMetadata() == 1);
        for (Block log : new Block[]{Blocks.LOG, Blocks.LOG2}) {
            ItemStack first = info.pick(log.getStateFromMeta(0), A), second = info.pick(log.getStateFromMeta(1), A);
            ItemStack sideways = info.pick(log.getStateFromMeta(5), B);
            check("Pick Block separates wood types and ignores log orientation (" + log.getRegistryName() + ")",
                    !BlockInfo.sameVariant(first, second) && BlockInfo.sameVariant(second, sideways));
        }
    }

    static void twilightLogs() throws Exception {
        Constructor<?> logConstructor = Class.forName("twilightforest.block.BlockTFMagicLog").getDeclaredConstructor();
        Constructor<?> coreConstructor = Class.forName("twilightforest.block.BlockTFMagicLogSpecial").getDeclaredConstructor();
        logConstructor.setAccessible(true);
        coreConstructor.setAccessible(true);
        Block log = (Block) logConstructor.newInstance(), core = (Block) coreConstructor.newInstance();
        Field holder = Class.forName("twilightforest.block.TFBlocks").getDeclaredField("magic_log");
        Field modifiers = Field.class.getDeclaredField("modifiers");
        modifiers.setAccessible(true);
        modifiers.setInt(holder, holder.getModifiers() & ~Modifier.FINAL);
        Object previous = holder.get(null);
        holder.set(null, log);
        GameData.getBlockItemMap().put(log, new ItemBlock(log));
        GameData.getBlockItemMap().put(core, new ItemBlock(core));
        try {
            IBlockState logState = log.getDefaultState(), coreState = core.getDefaultState();
            BlockInfo regular = drops(new Random());
            BlockInfo.Placed from = new BlockInfo.Placed(A, logState, regular.pick(logState, A), 2);
            BlockInfo.Placed to = new BlockInfo.Placed(B, coreState, regular.pick(coreState, B), 2);
            check("Twilight Forest: time logs and cores stay separate in both directions",
                    !regular.links(from, to, true) && !regular.links(to, from, true));
            BlockInfo expansion = drops(new Random(), new ItemStack(Items.DIAMOND_PICKAXE), true, true);
            from = new BlockInfo.Placed(A, logState, expansion.pick(logState, A), 2);
            to = new BlockInfo.Placed(B, coreState, expansion.pick(coreState, B), 2);
            check("Twilight Forest: Expansion links time logs and cores in both directions",
                    expansion.links(from, to, false) && expansion.links(to, from, false));
        } finally {
            GameData.getBlockItemMap().remove(log);
            GameData.getBlockItemMap().remove(core);
            holder.set(null, previous);
        }
    }

    static boolean links(Search<Void> search, ItemStack from, ItemStack to) throws Exception {
        return connects(search, from, null, to, null, null);
    }

    static <T> boolean connects(Search<T> search, ItemStack first, T from, ItemStack second, T to, Search.Link<T> blockLinks) throws Exception {
        Method compare = Search.class.getDeclaredMethod("compare", Candidate.class, Candidate.class, Search.Link.class);
        compare.setAccessible(true);
        return (boolean) compare.invoke(search, new Candidate<>(null, search.ores(first), from, null, null),
                new Candidate<>(null, search.ores(second), to, null, null), blockLinks);
    }

    /** Which block classes count as one family, from Codex's VeinRulesCheck. */
    static void families() throws Exception {
        BlockInfo info = drops(new Random());
        Method family = BlockInfo.class.getDeclaredMethod("sameFamily", Class.class, Class.class);
        family.setAccessible(true);
        check("families: plain Block is no family, of itself or of a subclass",
                !(boolean) family.invoke(info, Block.class, Block.class) && !(boolean) family.invoke(info, BlockOldLeaf.class, Block.class));
        check("families: leaves are one family", (boolean) family.invoke(info, BlockOldLeaf.class, BlockLeaves.class));
        check("families: siblings under BlockBush are one family", (boolean) family.invoke(info, BlockTallGrass.class, BlockDoublePlant.class));
    }

    static BlockInfo drops(Random random) throws Exception {
        return drops(random, new ItemStack(Items.DIAMOND_PICKAXE));
    }

    static BlockInfo drops(Random random, ItemStack tool) throws Exception {
        return drops(random, tool, false, true);
    }

    static BlockInfo drops(Random random, ItemStack tool, boolean expansion, boolean extended) throws Exception {
        World world = (World) unsafe.allocateInstance(TestWorld.class);
        unsafe.putObject(world, unsafe.objectFieldOffset(World.class.getDeclaredField("rand")), random);
        return new BlockInfo(world, null, tool, null, settings(true, expansion, true), extended);
    }

    /** Whether BlockInfo keeps the value by state for the class, from its code. */
    static boolean reads(BlockInfo info, Class<?> type, String value) throws Exception {
        Method code = BlockInfo.class.getDeclaredMethod("code", Class.class);
        code.setAccessible(true);
        Object facts = code.invoke(info, type);
        Field field = facts.getClass().getDeclaredField(value);
        field.setAccessible(true);
        return field.getBoolean(facts);
    }

    static void check(String name, boolean ok) {
        System.out.println((ok ? "ok   " : "FAIL ") + name);
        if (!ok) fails++;
    }

}
