import sun.misc.Unsafe;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.common.util.FakePlayer;
import dev.felnull.mekanismtweaks.enchant.LevelExperience;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.misc.BlockInfo;
import dev.felnull.mekanismtweaks.misc.GabaAna;
import dev.felnull.mekanismtweaks.misc.GabaAna.Harvest;
import dev.felnull.mekanismtweaks.misc.GabaAna.Search;
import dev.felnull.mekanismtweaks.misc.GabaAna.Search.Candidate;
import dev.felnull.mekanismtweaks.misc.GabaAna.Search.OreNames;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerEnergy;
import dev.felnull.mekanismtweaks.misc.MiningPower;
import dev.felnull.mekanismtweaks.misc.MiningSections;
import dev.felnull.mekanismtweaks.misc.mixin.MiningSectionPalette;
import mekanism.api.Coord4D;
import net.minecraft.block.Block;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.init.Bootstrap;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.BlockStateContainer;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.chunk.IBlockStatePalette;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraft.world.gen.ChunkProviderServer;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;

/** Traversal and chunk filtering against actual chunk storage, without loading a world. */
public class GabaAnaSearchCheck {

    private static final Coord4D START = at(0, 0, 0);
    private static IBlockState stone;

    public static void main(String[] args) throws Exception {
        GabaAnaCheck.initMinecraft();
        stone = Blocks.STONE.getDefaultState();
        if (args.length == 1 && args[0].equals("section-window-benchmark")) {
            sectionWindowBenchmark();
            return;
        }
        experience();
        directions();
        facingOrder();
        attackEnergy();
        for (boolean depthFirst : new boolean[]{true, false}) {
            orderAndHarvest(depthFirst);
            cache(depthFirst);
            pickBlock(depthFirst);
            paletteChangesDuringHarvest(depthFirst);
        }
        reach();
        veinReach();
        distanceVeinCalculation();
        indexedOrder();
        skipsFarSections();
        sectionWindowEdges();
        sectionCandidates();
        sectionPalettes();
        queuedPaletteRechecksKnownStates();
        paletteSectionReuse();
        minerSections();
        System.exit(GabaAnaCheck.fails == 0 ? 0 : 1);
    }

    private static void directions() throws Exception {
        Field neighbors = GabaAna.class.getDeclaredField("neighbors");
        Field offsetsField = neighbors.getType().getDeclaredField("offsets"), ranksField = neighbors.getType().getDeclaredField("ranks");
        for (Field member : Arrays.asList(neighbors, offsetsField, ranksField)) member.setAccessible(true);
        Method nearest = neighbors.getType().getDeclaredMethod("nearest", int.class, int.class, int.class);
        Method layers = neighbors.getType().getDeclaredMethod("layers", int.class);
        nearest.setAccessible(true);
        layers.setAccessible(true);
        int[] faces = {0, 0, -1, 0, 1, 0, 0, -1, 0, -1, 0, 0, 1, 0, 0, 0, 0, 1};
        for (int range : new int[]{0, 1, 2, 3}) {
            settings(true, range);
            Object table = neighbors.get(null);
            byte[] offsets = (byte[]) offsetsField.get(table);
            int[] ranks = (int[]) ranksField.get(table);
            Set<Coord4D> unique = new HashSet<>();
            int previous = 0, limit = Math.max(range, 1);
            int side = 2 * limit + 1;
            boolean ordered = offsets.length >= faces.length;
            boolean inverse = ranks[(limit * side + limit) * side + limit] == -1;
            for (int i = 0; i < faces.length && ordered; i++) ordered = offsets[i] == faces[i];
            for (int i = 0; i < offsets.length; i += 3) {
                int x = offsets[i], y = offsets[i + 1], z = offsets[i + 2];
                int distance = x * x + y * y + z * z;
                ordered &= distance > 0 && distance >= previous && Math.abs(x) <= limit && Math.abs(y) <= limit && Math.abs(z) <= limit;
                inverse &= ranks[((x + limit) * side + y + limit) * side + z + limit] == i;
                previous = distance;
                unique.add(at(x, y, z));
            }
            int width = 2 * range + 1;
            check("range " + range + ": all offsets, facing-order faces first, squared distance order",
                    ordered && unique.size() == offsets.length / 3 && unique.size() == (range == 0 ? 6 : width * width * width - 1));
            settings(false, range);
            check("range " + range + ": configured inverse ranks match the offsets and are reused", inverse && table == neighbors.get(null));
            boolean geometry = true;
            for (int coordinate : new int[]{-273, -16, -1, 0, 15, 16, 31, 255}) {
                int first = (coordinate - limit) >> 4, last = (coordinate + limit) >> 4;
                for (int scale = 0; scale <= 4; scale++) {
                    int areaWidth = 1 << scale;
                    for (int section = first & -areaWidth; section <= last; section += areaWidth) {
                        int min = section << 4, max = min + (areaWidth << 4) - 1;
                        int closest = Math.max(min, Math.min(max, coordinate));
                        geometry &= (int) nearest.invoke(table, section, coordinate, scale) == closest - coordinate + limit;
                    }
                }
                int expectedLayers = 0;
                for (int y = Math.max(0, coordinate - limit); y <= Math.min(255, coordinate + limit); y++) expectedLayers |= 1 << (y >> 4);
                geometry &= (int) layers.invoke(table, coordinate) == expectedLayers;
            }
            check("range " + range + ": configured section bounds match the geometry across chunk and height edges", geometry);
        }
    }

    private static void facingOrder() throws Exception {
        EntityPlayerMP player = (EntityPlayerMP) GabaAnaCheck.unsafe.allocateInstance(EntityPlayerMP.class);
        player.rotationYaw = player.rotationYawHead = 180;
        Field miner = GabaAna.class.getDeclaredField("miner"), windowField = Search.class.getDeclaredField("window");
        miner.setAccessible(true);
        windowField.setAccessible(true);
        @SuppressWarnings("unchecked") ThreadLocal<EntityPlayerMP> context = (ThreadLocal<EntityPlayerMP>) miner.get(null);
        context.set(player);
        try {
            int[][] expected = {
                    {0, 0, -1, 0, 1, 0, 0, -1, 0, -1, 0, 0, 1, 0, 0, 0, 0, 1},
                    {0, -1, 0, 0, 0, -1, 0, 0, 1, -1, 0, 0, 1, 0, 0, 0, 1, 0},
                    {0, 1, 0, 0, 0, 1, 0, 0, -1, -1, 0, 0, 1, 0, 0, 0, -1, 0}
            };
            float[] pitch = {0, 90, -90};
            for (int direction = 0; direction < pitch.length; direction++) {
                player.rotationPitch = pitch[direction];
                Search<Void> search = new Search<>(START, new HashSet<>(), 8, settings(true, 2), true, 64, TestWorld.create());
                Object window = windowField.get(search);
                Method x = window.getClass().getDeclaredMethod("offsetX", int.class), y = window.getClass().getDeclaredMethod("offsetY", int.class);
                Method z = window.getClass().getDeclaredMethod("offsetZ", int.class), rank = window.getClass().getDeclaredMethod("rank", int.class, int.class, int.class);
                for (Method method : Arrays.asList(x, y, z, rank)) method.setAccessible(true);
                boolean ordered = true;
                for (int offset = 0; offset < 124 * 3; offset += 3) {
                    int dx = (int) x.invoke(window, offset), dy = (int) y.invoke(window, offset), dz = (int) z.invoke(window, offset);
                    if (offset < 18) ordered &= dx == expected[direction][offset] && dy == expected[direction][offset + 1] && dz == expected[direction][offset + 2];
                    ordered &= (int) rank.invoke(window, dx + 2, dy + 2, dz + 2) == offset;
                }
                check("looking north at pitch " + pitch[direction] + ": rotates faces and preserves inverse ranks", ordered);
            }
        } finally {
            context.remove();
        }
    }

    /** From a player at a level of its own, no further than the most asked for. */
    private static void experience() throws Exception {
        Field theUnsafe = Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        EntityPlayer player = (EntityPlayer) ((Unsafe) theUnsafe.get(null)).allocateInstance(FakePlayer.class);
        player.experienceLevel = 7;
        Method addUp = LevelExperience.class.getDeclaredMethod("addUp", EntityPlayer.class, int.class, double.class);
        addUp.setAccessible(true);
        Field known = LevelExperience.class.getDeclaredField("known");
        known.setAccessible(true);
        addUp.invoke(null, player, 100000, 1395D);
        check("Levels are added up until past the most, 1395 (" + known.getInt(null) + ")", known.getInt(null) == 31 && LevelExperience.to(100000, 1395) == 1507);
        addUp.invoke(null, player, 100000, Double.MAX_VALUE);
        check("Experience to a level follows xpBarCap, as 4.5 level^2 - 162.5 level + 2220 past 31",
                LevelExperience.to(0) == 0 && LevelExperience.to(16) == 352 && LevelExperience.to(30) == 1395 && LevelExperience.to(100000) == 4.5 * 1e10 - 162.5 * 1e5 + 2220 && player.experienceLevel == 7);
    }

    private static void attackEnergy() {
        MekanismTweaks.enableDamageAtomicDisassembler = true;
        MekanismTweaks.energyPerXp = 400;
        ItemStack plain = new ItemStack(Items.DIAMOND_SWORD);
        EnchantmentEffect.Hit full = atomicDisassemblerHit(plain, EnumCreatureAttribute.UNDEFINED, 1e12);
        EnchantmentEffect.Hit half = atomicDisassemblerHit(plain, EnumCreatureAttribute.UNDEFINED, 1000);
        check("An unenchanted hit is Mekanism's, 20 for 2000 J and 12 at half of it", full.damage == 20 && full.energy == 2000 && half.damage == 12 && half.energy == 1000);

        ItemStack sharp = new ItemStack(Items.DIAMOND_SWORD);
        sharp.addEnchantment(Enchantments.SHARPNESS, 5);
        EnchantmentEffect.Hit sharpness = atomicDisassemblerHit(sharp, EnumCreatureAttribute.UNDEFINED, 1e12);
        check("Sharpness V multiplies the powered 16 by 4 for the experience to the table's level 1035, Sharpness XCV's",
                sharpness.damage == 68 && sharpness.energy == 2000 + 400 * LevelExperience.to(1035));
        double stored = 2000 + (sharpness.energy - 2000) / 2;
        EnchantmentEffect.Hit shortOfEnergy = atomicDisassemblerHit(sharp, EnumCreatureAttribute.UNDEFINED, stored);
        check("Short of energy, the enchantments' part goes down first", shortOfEnergy.damage > 20 && shortOfEnergy.damage < 68 && shortOfEnergy.energy <= stored);

        ItemStack holy = new ItemStack(Items.DIAMOND_SWORD);
        holy.addEnchantment(Enchantments.SMITE, 5);
        EnchantmentEffect.Hit undead = atomicDisassemblerHit(holy, EnumCreatureAttribute.UNDEAD, 1e12);
        EnchantmentEffect.Hit other = atomicDisassemblerHit(holy, EnumCreatureAttribute.UNDEFINED, 1e12);
        check("Smite V multiplies by 13.5 against the undead for the table's level 637, Smite LXXX's, and nothing against others",
                undead.damage == 220 && undead.energy == 2000 + 400 * LevelExperience.to(637) && other.damage == 20 && other.energy == 2000);
        check("Atomic Disassembler vein energy scales by successful harvests, without the Meka-Tool's count limit factor",
                AtomicDisassemblerEnergy.veinMultiplier(2) == 1
                        && Math.abs(AtomicDisassemblerEnergy.veinMultiplier(10) - Math.pow(2, 2D / 3)) < 1E-9);
    }

    /** The Atomic Disassembler's hit with Mekanism's defaults, 4 unpowered to 20 for 2000 J, which AtomicDisassemblerEnergy.hit reads from MekanismConfig. */
    private static EnchantmentEffect.Hit atomicDisassemblerHit(ItemStack stack, EnumCreatureAttribute creature, double stored) {
        return EnchantmentEffect.meleeHit(stack, creature, 4, 16, 2000, stored);
    }

    private static void orderAndHarvest(boolean depthFirst) throws Exception {
        String order = depthFirst ? "DFS" : "BFS";
        TestWorld world = TestWorld.create();
        Coord4D first = at(0, -1, 0), deep = at(0, -2, 0), other = at(1, 0, 0), last = at(0, 0, 1);
        for (Coord4D position : Arrays.asList(START, first, deep, other, last)) world.put(position, stone);
        GabaAna settings = settings(depthFirst, 0);
        check(order + ": capped vein order", stones(world, settings, 2, false, 0).equals(Arrays.asList(START, first, depthFirst ? deep : other)));

        List<Coord4D> attempts = new ArrayList<>();
        List<Coord4D> found = new Harvest(null, position -> {
            attempts.add(position);
            return position.equals(first) ? Harvest.Result.SKIP : Harvest.Result.MINED;
        }).during(() -> stones(world, settings, 2, false, 0));
        check(order + ": a protected block is tried once, cannot bridge, and does not count toward the cap",
                attempts.equals(Arrays.asList(first, other, last)) && found.equals(Arrays.asList(START, other, last)));

        attempts.clear();
        found = new Harvest(null, position -> {
            attempts.add(position);
            return position.equals(last) ? Harvest.Result.STOP : Harvest.Result.MINED;
        }).during(() -> stones(world, settings, 8, false, 0));
        check(order + ": no further harvest attempts after power runs out",
                attempts.equals(depthFirst ? Arrays.asList(first, deep, other, last) : Arrays.asList(first, other, last))
                        && found.equals(depthFirst ? Arrays.asList(START, first, deep, other) : Arrays.asList(START, first, other)));
    }

    private static void cache(boolean depthFirst) throws Exception {
        TestWorld world = TestWorld.create();
        Coord4D branch = at(0, -1, 0), bridge = at(1, -1, 0), target = at(1, 0, 0), rejected = at(-1, 0, 0);
        for (Coord4D position : Arrays.asList(START, branch, bridge, target, rejected)) world.put(position, stone);
        Map<Coord4D, String> types = new HashMap<>();
        types.put(START, "root");
        types.put(branch, "branch");
        types.put(bridge, "branch");
        types.put(target, "target");
        types.put(rejected, "target");
        Map<String, Integer> comparisons = new HashMap<>();
        Map<Coord4D, Integer> reads = new HashMap<>();
        Set<Coord4D> found = new LinkedHashSet<>();
        Search<String> search = new Search<>(START, found, 16, settings(depthFirst, 0), false, 0, world);
        search.follow(new Candidate<>(START, OreNames.EMPTY, "root", null, null), (current, position) -> {
            String type = types.get(position);
            if (type == null) return Candidate.skip();
            reads.merge(position.clone(), 1, Integer::sum);
            return new Candidate<>(null, OreNames.EMPTY, type, null, null);
        }, (source, candidate, ores) -> {
            comparisons.merge(source + "/" + candidate, 1, Integer::sum);
            return !source.equals("root") || !candidate.equals("target");
        }, type -> type);
        check((depthFirst ? "DFS" : "BFS") + ": caches positions and directed comparisons, and allows a different source to link",
                found.equals(new HashSet<>(Arrays.asList(START, branch, bridge, target))) && reads.getOrDefault(target, 0) == 1
                        && comparisons.values().stream().allMatch(calls -> calls == 1)
                        && comparisons.containsKey("branch/target") && comparisons.containsKey("root/target"));
    }

    private static void pickBlock(boolean depthFirst) throws Exception {
        TestWorld world = TestWorld.create();
        BlockDoublePlant flower = (BlockDoublePlant) Blocks.DOUBLE_PLANT;
        IBlockState upper = flower.getDefaultState().withProperty(BlockDoublePlant.HALF, BlockDoublePlant.EnumBlockHalf.UPPER);
        Coord4D rose = at(0, 0, 1), protectedLilac = at(1, 0, 0), beyond = at(2, 0, 0);
        for (Coord4D position : Arrays.asList(START, rose, protectedLilac, beyond)) {
            world.put(position, upper);
            world.put(at(position.x, -1, position.z), flower.getDefaultState().withProperty(BlockDoublePlant.VARIANT,
                    position.equals(rose) ? BlockDoublePlant.EnumPlantType.ROSE : BlockDoublePlant.EnumPlantType.SYRINGA));
        }
        BlockInfo blocks = new BlockInfo(world, null, ItemStack.EMPTY, null, settings(depthFirst, 0), true);
        ItemStack pick = blocks.pick(upper, START.getPos());
        List<Coord4D> attempts = new ArrayList<>();
        Set<Coord4D> found = new LinkedHashSet<>();
        new Harvest(null, position -> {
            attempts.add(position);
            return Harvest.Result.SKIP;
        }).during(() -> {
            GabaAna.followSameBlock(START, found, 16, GabaAna.of(null), true, 64, world, (chunk, position) ->
                    position.y == START.y && chunk.getBlockState(position.getPos()).getBlock() == flower
                            && BlockInfo.sameVariant(pick, blocks.pick(upper, position.getPos())));
            return found;
        });
        check((depthFirst ? "DFS" : "BFS") + ": upper flowers use their position for Pick Block, and protection stops the hop",
                found.equals(Collections.singleton(START)) && attempts.equals(Collections.singletonList(protectedLilac)));
    }

    private static void reach() throws Exception {
        TestWorld world = TestWorld.create();
        for (int x = 0; x <= 320; x++) world.put(at(x, 0, 0), stone);
        world.put(at(321, 0, 0), Blocks.DIRT.getDefaultState());
        GabaAna settings = settings(false, 0);
        check("An unrestricted window does not request unloaded chunks", stones(world, settings, 400, false, 0).size() == 321);
        check("Extended Vein keeps its radius even past 255", stones(world, settings, 400, true, 300).size() == 301);

        world = TestWorld.create();
        world.put(START, stone);
        world.put(at(1, 0, 0), stone);
        Set<Coord4D> probes = new HashSet<>(), found = new LinkedHashSet<>();
        GabaAna.followSameBlock(START, found, 8, settings(true, 17), true, 128, world, (chunk, position) -> {
            if (!probes.add(position.clone())) throw new AssertionError("repeated probe: " + position);
            return chunk.getBlockState(position.getPos()) == stone;
        });
        check("wide search reuses the section's explored positions and skips empty layers", found.size() == 2 && probes.size() == 4095);
    }

    private static void veinReach() throws Exception {
        ItemStack ore = new ItemStack(Blocks.IRON_ORE);
        OreDictionary.registerOre("oreGabaAnaReach", ore);
        TestWorld world = TestWorld.create();
        for (int x = 0; x <= 12; x++) world.put(at(x, 0, 0), Blocks.IRON_ORE.getDefaultState());
        for (int y = -12; y <= 12; y++) world.put(at(0, y, 2), Blocks.IRON_ORE.getDefaultState());
        for (boolean extended : new boolean[]{false, true}) {
            GabaAna settings = settings(true, 2);
            Set<Coord4D> oreVein = new LinkedHashSet<>();
            Search<Void> ores = new Search<>(START, oreVein, 127, settings, extended, 5, world);
            ores.follow(new Candidate<>(START, ores.ores(ore), null, null, null), (search, pos) ->
                    pos.z == 0 && pos.y == START.y && pos.x >= 0 && pos.x <= 12
                            ? new Candidate<>(null, search.ores(ore), null, null, null) : Candidate.skip(), null);
            check("Sideways uses the distance limit in " + (extended ? "Extended" : "Vein"), oreVein.size() == 6);

            Coord4D columnStart = at(0, 0, 2);
            Set<Coord4D> column = new LinkedHashSet<>();
            Search<Void> tower = new Search<>(columnStart, column, 127, settings, extended, 5, world);
            tower.follow(new Candidate<>(columnStart, tower.ores(ore), null, null, null), (search, pos) ->
                    pos.x == 0 && pos.z == 2 && pos.y >= at(0, -12, 2).y && pos.y <= at(0, 12, 2).y
                            ? new Candidate<>(null, search.ores(ore), null, null, null) : Candidate.skip(), null);
            check("Unified mode has no vertical distance limit in " + (extended ? "Extended" : "Vein"),
                    column.contains(at(0, 12, 2)) && column.contains(at(0, -12, 2)));
        }
    }

    private static void distanceVeinCalculation() throws Exception {
        MekanismTweaks.atomicDisassemblerUnifiedVeinCalc = false;
        try {
            TestWorld world = TestWorld.create();
            Coord4D near = at(2, 0, 0), far = at(4, 0, 0);
            for (Coord4D pos : Arrays.asList(START, near, far)) world.put(pos, stone);
            ItemStack ore = new ItemStack(Blocks.IRON_ORE);
            OreDictionary.registerOre("oreGabaAnaDistance", ore);
            for (boolean depthFirst : new boolean[]{true, false}) {
                Set<Coord4D> found = new LinkedHashSet<>();
                Search<Void> search = new Search<>(START, found, 16, settings(depthFirst, 2), true, 2, world);
                Map<Coord4D, Double> costs = new HashMap<>();
                search.recordDistanceCosts(costs::put);
                search.follow(new Candidate<>(START, OreNames.EMPTY, null, null, null), (active, pos) -> {
                    if (pos.equals(near)) return new Candidate<>(null, OreNames.EMPTY, null, null, null);
                    if (pos.equals(far)) return new Candidate<>(null, active.ores(ore), null, null, null);
                    return Candidate.skip();
                }, (from, to, match) -> true);
                check("Distance mode charges distance squared times jump squared for Extended matches",
                        costs.getOrDefault(near, 0D) == 16D);
                check("Distance mode lets ore targets continue beyond the range and uses the Vein curve",
                        found.contains(far) && costs.getOrDefault(far, 0D) == 16D);
            }
            check("Distance mode measures upward and downward from the anchor",
                    MiningPower.withinVeinRange(0, 2, 0, 2) && !MiningPower.withinVeinRange(0, 3, 0, 2)
                            && !MiningPower.withinVeinRange(0, -3, 0, 2));
        } finally {
            MekanismTweaks.atomicDisassemblerUnifiedVeinCalc = true;
        }
    }

    private static void indexedOrder() throws Exception {
        TestWorld world = TestWorld.create();
        world.put(START, stone);
        world.put(at(-1, 0, 0), stone);
        Search<Void> search = new Search<>(START, new LinkedHashSet<>(), 8, settings(true, 17), true, 128, world);
        settings(true, 2);
        Field lookup = Search.class.getDeclaredField("window");
        lookup.setAccessible(true);
        Object window = lookup.get(search);
        Class<?> frameType = Class.forName(Search.class.getName() + "$Frame");
        Constructor<?> frame = frameType.getDeclaredConstructor(Candidate.class, Coord4D.class, int.class, int.class, int.class);
        Method next = frameType.getDeclaredMethod("next", window.getClass(), boolean.class);
        Field index = window.getClass().getDeclaredField("spatial");
        Field neighbors = window.getClass().getDeclaredField("neighbors");
        Field offsets = neighbors.getType().getDeclaredField("offsets");
        for (java.lang.reflect.AccessibleObject member : Arrays.asList(frame, next, index, neighbors, offsets)) member.setAccessible(true);

        Candidate<Void> source = new Candidate<>(START, OreNames.EMPTY, null, null, null);
        Object current = frame.newInstance(source, START, START.x, START.y, START.z);
        List<Integer> order = new ArrayList<>();
        boolean directPrefix = true;
        for (int offset; (offset = (int) next.invoke(current, window, false)) >= 0;) {
            order.add(offset);
            if (offset < 256 * 3) directPrefix &= index.get(window) == null;
        }
        List<Integer> expected = new ArrayList<>();
        byte[] directions = (byte[]) offsets.get(neighbors.get(window));
        for (int i = 0; i < directions.length; i += 3) {
            int x = directions[i], y = directions[i + 1], z = directions[i + 2];
            if (i < 256 * 3 || x >= -16 && x < 16 && y >= 0 && y < 16 && z >= 0 && z < 16) expected.add(i);
        }
        check("a sparse first frame switches after 256 offsets and preserves distance and direction order",
                directPrefix && index.get(window) != null && order.equals(expected));
    }

    private static void skipsFarSections() throws Exception {
        TestWorld world = TestWorld.create();
        Coord4D first = at(5, 0, 0), second = at(10, 0, 0), farther = at(16, 0, 0);
        for (Coord4D position : Arrays.asList(START, first, second, farther)) world.put(position, stone);
        Chunk nearChunk = world.column(0, 0), farChunk = world.column(1, 0);
        int[] visits = {0, 0};
        Set<Coord4D> found = new LinkedHashSet<>();
        GabaAna.followSameBlock(START, found, 2, settings(true, 17), true, 128, world,
                (chunk, pos) -> chunk.getBlockState(pos.getPos()) == stone,
                (from, chunk, layer, remember) -> {
                    if (chunk == nearChunk) visits[0]++;
                    if (chunk == farChunk) visits[1]++;
                    return false;
                });
        check("opens only sections that can beat the candidate and walks the repeated gap directly",
                new ArrayList<>(found).equals(Arrays.asList(START, first, second)) && visits[0] == 1 && visits[1] == 0);
    }

    private static void sectionCandidates() throws Exception {
        Class<?> typeClass = Class.forName(Search.class.getName() + "$BlockType");
        Class<?> sectionClass = Class.forName(Search.class.getName() + "$Section");
        Class<?> activeClass = Class.forName(Search.class.getName() + "$ActiveSection");
        Class<?> profileClass = Class.forName(GabaAna.class.getPackage().getName() + ".VeinProfile");
        Constructor<?> type = typeClass.getDeclaredConstructor(int.class), newSection = sectionClass.getDeclaredConstructor();
        Constructor<?> newActive = activeClass.getDeclaredConstructor(int.class, BitSet.class, Chunk.class);
        Method learn = typeClass.getDeclaredMethod("remember", typeClass, boolean.class);
        Method classify = sectionClass.getDeclaredMethod("add", int.class, typeClass);
        Method remove = activeClass.getDeclaredMethod("remove", int.class, profileClass);
        Method candidates = activeClass.getDeclaredMethod("hasCandidateInRange", typeClass, int.class, int.class, int.class, int.class, profileClass);
        Method candidateCount = activeClass.getDeclaredMethod("candidates", typeClass);
        Method rejections = sectionClass.getDeclaredMethod("rejections", typeClass, profileClass);
        Field types = activeClass.getDeclaredField("types");
        for (java.lang.reflect.AccessibleObject member : Arrays.asList(type, newSection, newActive, learn, classify, remove, candidates, candidateCount, rejections, types))
            member.setAccessible(true);
        Object firstSource = type.newInstance(0), secondSource = type.newInstance(1), soil = type.newInstance(2), rock = type.newInstance(3);
        Object section = newSection.newInstance();
        BitSet active = new BitSet();
        active.set(0);
        active.set(16);
        Object placed = newActive.newInstance(0, active, null);
        types.set(placed, section);
        classify.invoke(section, 0, soil);
        learn.invoke(firstSource, soil, false);
        learn.invoke(secondSource, rock, false);
        check("rank projection counts unknown positions and subtracts only this source's known rejections",
                (int) candidateCount.invoke(placed, firstSource) == 1 && (int) candidateCount.invoke(placed, secondSource) == 2);

        boolean deferred = rejections.invoke(section, firstSource, null) == null;
        boolean blocked = !(boolean) candidates.invoke(placed, firstSource, 16, 16, 16, 16, null);
        BitSet first = (BitSet) rejections.invoke(section, firstSource, null);
        check("one rejected position is cached for the source that checked it", deferred && blocked && first != null
                && first.cardinality() == 1 && first.get(0) && (boolean) candidates.invoke(placed, secondSource, 16, 16, 16, 16, null));
        check("an unclassified position is still available", (boolean) candidates.invoke(placed, firstSource, 16, 15, 16, 16, null));
        classify.invoke(section, 16, rock);
        learn.invoke(firstSource, rock, false);
        check("a new rejection is added to the existing mask as the position is revisited",
                !(boolean) candidates.invoke(placed, firstSource, 16, 15, 16, 16, null)
                        && first == rejections.invoke(section, firstSource, null) && first.get(16));
        remove.invoke(placed, 0, null);
        check("a removed position stays unavailable even for another source",
                !(boolean) candidates.invoke(placed, secondSource, 16, 15, 16, 16, null));
    }

    private static void sectionWindowEdges() throws Exception {
        TestWorld world = TestWorld.create();
        Coord4D edge = at(20, 0, 0);
        world.put(edge, stone);
        Search<Void> search = new Search<>(START, new LinkedHashSet<>(), 8, settings(true, 17), true, 128, world);
        Field lookup = Search.class.getDeclaredField("window");
        lookup.setAccessible(true);
        Object window = lookup.get(search);
        Method sectionAt = window.getClass().getDeclaredMethod("section", int.class, int.class, int.class);
        sectionAt.setAccessible(true);
        Object section = sectionAt.invoke(window, edge.x, edge.y, edge.z);
        Field active = section.getClass().getDeclaredField("active"), remaining = section.getClass().getDeclaredField("remaining");
        active.setAccessible(true);
        remaining.setAccessible(true);
        BitSet positions = (BitSet) active.get(section);
        positions.clear();
        positions.set(4 << 8);
        remaining.setInt(section, 1);

        Class<?> frameType = Class.forName(Search.class.getName() + "$Frame");
        Constructor<?> frame = frameType.getDeclaredConstructor(Candidate.class, Coord4D.class, int.class, int.class, int.class);
        Method next = frameType.getDeclaredMethod("next", window.getClass(), boolean.class);
        Field nextOffset = frameType.getDeclaredField("nextOffset"), neighbors = window.getClass().getDeclaredField("neighbors");
        Field directions = neighbors.getType().getDeclaredField("offsets");
        for (java.lang.reflect.AccessibleObject member : Arrays.asList(frame, next, nextOffset, neighbors, directions)) member.setAccessible(true);
        Candidate<Void> source = new Candidate<>(START, OreNames.EMPTY, null, null, null);
        Object before = frame.newInstance(source, null, 2, edge.y, edge.z), after = frame.newInstance(source, null, 3, edge.y, edge.z);
        nextOffset.setInt(before, 256 * 3);
        nextOffset.setInt(after, 256 * 3);
        int outside = (int) next.invoke(before, window, true), inside = (int) next.invoke(after, window, true);
        byte[] offsets = (byte[]) directions.get(neighbors.get(window));
        check("a reused section can enter through the exact edge of the next window", outside < 0 && inside >= 0
                && offsets[inside] == 17 && offsets[inside + 1] == 0 && offsets[inside + 2] == 0);
    }

    private static void sectionPalettes() throws Exception {
        TestWorld world = TestWorld.create();
        Coord4D outside = at(16, 0, 0), target = at(0, 0, 16);
        IBlockState mycelium = Blocks.MYCELIUM.getDefaultState();
        world.put(START, mycelium);
        world.put(at(0, -1, 0), stone);
        world.put(outside, stone);
        world.put(target, mycelium);
        world.attachPalette(outside);
        world.attachPalette(target);

        GabaAna settings = settings(true, 17);
        BlockInfo states = new BlockInfo(world, null, ItemStack.EMPTY, null, settings, true);
        Set<Coord4D> found = new LinkedHashSet<>();
        Search<IBlockState> search = new Search<>(START, found, 2, settings, true, 128, world);
        BiPredicate<Candidate<?>, IBlockState> rejects = (from, state) -> state == Blocks.AIR.getDefaultState()
                || Search.rejectsCachedState(from, states.knownState(state));
        Candidate<IBlockState> starting = new Candidate<>(START, OreNames.EMPTY, mycelium, mycelium, null);
        int[] read = {0, 0};
        search.follow(starting, (current, position) -> {
            if (position.x >= 16) read[0]++;
            if (position.z >= 16) read[1]++;
            IBlockState state = current.inspectionChunk().getBlockState(position.x, position.y, position.z);
            if (state == Blocks.AIR.getDefaultState()) return Candidate.skip();
            BlockInfo.State info = states.state(state);
            Candidate<IBlockState> known = current.cachedState(info);
            return known == null ? current.rememberState(info, new Candidate<>(null, OreNames.EMPTY, state, state, null)) : known;
        }, (from, to, ores) -> from == to, state -> state,
                (from, chunk, layer, remember) -> MiningSections.rejectsPalette(world, chunk, layer, from, rejects, remember));
        check("normal: a wholly rejected palette skips the section, and an unknown state stays eligible",
                read[0] == 0 && read[1] > 0 && found.equals(new HashSet<>(Arrays.asList(START, target))));

        found.clear();
        read[0] = 0;
        GabaAna.followSameBlock(START, found, 2, settings, true, 128, world, (chunk, position) -> {
            if (position.x >= 16) read[0]++;
            return chunk.getBlockState(position.x, position.y, position.z) == mycelium;
        }, (from, chunk, layer, remember) -> MiningSections.rejectsPalette(world, chunk, layer, Blocks.MYCELIUM,
                (block, state) -> state.getBlock() != block, remember));
        check("sneaking: the same section traversal skips a palette without the starting block",
                read[0] == 0 && found.equals(new HashSet<>(Arrays.asList(START, target))));

        TestPalette data = world.attachPalette(outside);
        int count = 0;
        for (Block block : Block.REGISTRY) {
            for (IBlockState state : block.getBlockState().getValidStates()) {
                int pos = count++;
                data.set(pos & 15, pos >> 8, (pos >> 4) & 15, state);
                if (count == 300) break;
            }
            if (count == 300) break;
        }
        check("a section using the global block-state registry stays eligible",
                !MiningSections.rejectsPalette(world, world.column(1, 0), outside.y >> 4, null, (from, state) -> true, null));
    }

    private static void queuedPaletteRechecksKnownStates() throws Exception {
        TestWorld world = TestWorld.create();
        IBlockState mycelium = Blocks.MYCELIUM.getDefaultState(), air = Blocks.AIR.getDefaultState();
        Coord4D upper = at(0, 17, 0);
        world.put(START, mycelium);
        world.put(at(1, 0, 0), Blocks.DIRT.getDefaultState());
        world.put(at(5, 0, 0), stone);
        world.put(upper, stone);
        world.attachPalette(START);
        world.attachPalette(upper);

        GabaAna settings = settings(true, 17);
        BlockInfo states = new BlockInfo(world, null, ItemStack.EMPTY, null, settings, true);
        Set<Coord4D> found = new LinkedHashSet<>();
        Search<IBlockState> search = new Search<>(START, found, 2, settings, true, 128, world);
        BiPredicate<Candidate<?>, IBlockState> rejects = (from, state) -> state == air
                || Search.rejectsCachedState(from, states.knownState(state));
        int[] upperReads = {0}, upperChecks = {0};
        search.follow(new Candidate<>(START, OreNames.EMPTY, mycelium, mycelium, null), (current, position) -> {
            if (position.y >> 4 == upper.y >> 4) upperReads[0]++;
            IBlockState state = current.inspectionChunk().getBlockState(position.getPos());
            if (state == air) return Candidate.skip();
            BlockInfo.State info = states.state(state);
            Candidate<IBlockState> cached = current.cachedState(info);
            return cached == null ? current.rememberState(info, new Candidate<>(null, OreNames.EMPTY, state, state, null)) : cached;
        }, (from, to, ores) -> from == to, state -> state, (from, chunk, layer, remember) -> {
            if (layer == upper.y >> 4) upperChecks[0]++;
            return MiningSections.rejectsPalette(world, chunk, layer, from, rejects, remember);
        });
        check("a queued section reuses a rejection learned before opening it (" + upperReads[0] + " position reads)",
                found.equals(Collections.singleton(START)) && upperChecks[0] == 2 && upperReads[0] == 0);
    }

    private static void paletteSectionReuse() throws Exception {
        TestWorld world = TestWorld.create();
        Coord4D outside = at(16, 0, 0);
        IBlockState mycelium = Blocks.MYCELIUM.getDefaultState();
        world.put(outside, stone);
        world.attachPalette(outside);

        Search<Void> search = new Search<>(at(2, 0, 2), new LinkedHashSet<>(), 8, settings(true, 17), true, 128, world);
        Field lookup = Search.class.getDeclaredField("window");
        lookup.setAccessible(true);
        Object window = lookup.get(search);
        Field sections = window.getClass().getDeclaredField("sections");
        Class<?> frameType = Class.forName(Search.class.getName() + "$Frame");
        Constructor<?> frame = frameType.getDeclaredConstructor(Candidate.class, Coord4D.class, int.class, int.class, int.class);
        Method next = frameType.getDeclaredMethod("next", window.getClass(), boolean.class);
        Field nextOffset = frameType.getDeclaredField("nextOffset");
        for (java.lang.reflect.AccessibleObject member : Arrays.asList(sections, frame, next, nextOffset)) member.setAccessible(true);

        int[] paletteChecks = {0};
        sections.set(window, (GabaAna.SectionFilter) (from, chunk, layer, remember) -> {
            paletteChecks[0]++;
            return MiningSections.rejectsPalette(world, chunk, layer, Blocks.MYCELIUM, (block, state) -> state.getBlock() != block, remember);
        });
        Candidate<Void> source = new Candidate<>(START, OreNames.EMPTY, null, null, null);
        Object first = frame.newInstance(source, null, 2, START.y, 2);
        nextOffset.setInt(first, 256 * 3);
        Object later = frame.newInstance(source, null, 3, START.y, 2);
        int firstOffset = (int) next.invoke(first, window, true);
        int repeated = (int) next.invoke(later, window, true);
        check("the index skips a rejected palette without rechecking the section",
                firstOffset < 0 && repeated < 0 && paletteChecks[0] == 1);

        Object shifted = frame.newInstance(source, null, 17, START.y, 2);
        nextOffset.setInt(shifted, 256 * 3);
        check("the palette decision survives a change in the nearby section window",
                (int) next.invoke(shifted, window, true) < 0 && paletteChecks[0] == 1);
    }

    private static void paletteChangesDuringHarvest(boolean depthFirst) throws Exception {
        Coord4D trigger = at(12, 0, 0), changed = at(-16, 0, 0), unchanged = at(0, 0, 16);
        IBlockState mycelium = Blocks.MYCELIUM.getDefaultState();
        TestWorld world = TestWorld.create();
        world.put(START, mycelium);
        world.put(trigger, mycelium);
        world.put(changed, stone);
        world.put(unchanged, stone);
        world.attachPalette(changed);
        world.attachPalette(unchanged);
        GabaAna settings = settings(depthFirst, 17);
        Set<Coord4D> found = new LinkedHashSet<>();
        int[] unchangedChecks = {0};
        new Harvest(null, position -> {
            if (position.equals(trigger)) {
                world.put(changed, mycelium);
                world.put(at(0, 0, 17), stone);
            }
            world.put(position, Blocks.AIR.getDefaultState());
            return Harvest.Result.MINED;
        }).during(() -> {
            GabaAna.followSameBlock(START, found, 8, settings, true, 128, world,
                    (chunk, position) -> chunk.getBlockState(position.x, position.y, position.z) == mycelium,
                    (from, chunk, layer, remember) -> {
                        if (chunk == world.column(0, 1)) unchangedChecks[0]++;
                        return MiningSections.rejectsPalette(world, chunk, layer, Blocks.MYCELIUM, (block, state) -> state.getBlock() != block, remember);
                    });
            return found;
        });
        check((depthFirst ? "DFS" : "BFS") + ": an appended palette state reopens its section only",
                new ArrayList<>(found).equals(Arrays.asList(START, trigger, changed)) && unchangedChecks[0] == 1);
    }

    private static void minerSections() throws Exception {
        TestWorld world = TestWorld.create();
        world.put(at(-1, -1, 0), stone);
        world.put(at(16, 0, 16), stone);
        world.column(0, 1);
        int min = -17, width = 35, minY = 79, area = width * width, size = area * 34;
        MiningSections sections = MiningSections.capture(world, min, min, width);
        int next = sections.nextIndex(0, minY, size);
        boolean ordered = true;
        int count = 0;
        for (int i = 0; i < size; i++) {
            int x = min + i % width, y = minY + i / area, z = min + i / width % width;
            boolean expected = (x >> 4) == -1 && (y >> 4) == 5 && (z >> 4) == 0
                    || (x >> 4) == 1 && (y >> 4) == 6 && (z >> 4) == 1;
            if (expected) {
                ordered &= next == i;
                next = sections.nextIndex(i + 1, minY, size);
                count++;
            }
        }
        check("Digital Miner skips empty and unloaded sections in X/Z/Y order", ordered && next == size && count == 4160);
    }

    private static void sectionWindowBenchmark() throws Exception {
        TestWorld world = TestWorld.create();
        IBlockState dirt = Blocks.DIRT.getDefaultState(), mycelium = Blocks.MYCELIUM.getDefaultState();
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                for (int y = -3; y <= 3; y++) world.put(at(x * 16, y * 16, z * 16), dirt);
            }
        }
        GabaAna settings = settings(true, 127);
        world.put(START, mycelium);
        for (int i = 0; i < 6; i++) {
            long[] reads = {0};
            Set<Coord4D> found = new LinkedHashSet<>();
            long started = System.nanoTime();
            GabaAna.followSameBlock(START, found, Integer.MAX_VALUE - 1, settings, true, 512, world, (chunk, position) -> {
                reads[0]++;
                return chunk.getBlockState(position.getPos()) == mycelium;
            });
            printBenchmark("mycelium", started, reads[0], found);
        }
        for (int x = -12; x < 20; x++) {
            for (int z = -12; z < 20; z++) {
                for (int y = 0; y < 12; y++) world.put(at(x, y, z), stone);
            }
        }
        for (int i = 0; i < 6; i++) {
            long[] reads = {0};
            Set<Coord4D> found = new LinkedHashSet<>();
            long started = System.nanoTime();
            Search<IBlockState> search = new Search<>(START, found, Integer.MAX_VALUE - 1, settings, true, 512, world);
            search.follow(new Candidate<>(START, OreNames.EMPTY, stone, stone, null), (current, position) -> {
                reads[0]++;
                IBlockState state = current.inspectionChunk().getBlockState(position.getPos());
                return state == Blocks.AIR.getDefaultState() ? Candidate.skip() : new Candidate<>(null, OreNames.EMPTY, state, state, null);
            }, (from, to, ores) -> from == to, state -> state);
            printBenchmark("stone", started, reads[0], found);
        }
    }

    private static void printBenchmark(String name, long started, long reads, Set<Coord4D> found) {
        long elapsed = System.nanoTime() - started;
        int order = 1;
        for (Coord4D position : found) order = 31 * order + position.hashCode();
        System.out.printf(java.util.Locale.ROOT, "BENCH %s %.3f ms reads=%d found=%d order=%d%n", name, elapsed / 1_000_000.0, reads, found.size(), order);
    }

    private static GabaAna settings(boolean depthFirst, int range) {
        GabaAna.setNeighborRange(range);
        try {
            return GabaAnaCheck.settings(true, false, depthFirst);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static List<Coord4D> stones(TestWorld world, GabaAna settings, int count, boolean extended, int reach) {
        Set<Coord4D> found = new LinkedHashSet<>();
        GabaAna.followSameBlock(START, found, count, settings, extended, reach, world,
                (chunk, position) -> chunk.getBlockState(position.getPos()) == stone);
        return new ArrayList<>(found);
    }

    private static Coord4D at(int x, int y, int z) {
        return new Coord4D(x, 96 + y, z, 0);
    }

    private static void check(String name, boolean ok) {
        GabaAnaCheck.check(name, ok);
    }

    private static class TestWorld extends World {

        TestWorld() {
            super(null, null, null, null, false);
        }

        static TestWorld create() throws InstantiationException {
            TestWorld world = (TestWorld) GabaAnaCheck.unsafe.allocateInstance(TestWorld.class);
            world.chunkProvider = new LoadedChunks();
            return world;
        }

        Chunk column(int x, int z) {
            return ((LoadedChunks) chunkProvider).chunks.computeIfAbsent(columnKey(x, z), key -> new Chunk(this, x, z));
        }

        void put(Coord4D position, IBlockState state) {
            ExtendedBlockStorage[] sections = column(position.x >> 4, position.z >> 4).getBlockStorageArray();
            int layer = position.y >> 4;
            if (sections[layer] == null) sections[layer] = new ExtendedBlockStorage(layer << 4, false);
            sections[layer].set(position.x & 15, position.y & 15, position.z & 15, state);
        }

        TestPalette attachPalette(Coord4D position) throws ReflectiveOperationException {
            ExtendedBlockStorage storage = column(position.x >> 4, position.z >> 4).getBlockStorageArray()[position.y >> 4];
            TestPalette palette = new TestPalette();
            for (int i = 0; i < 4096; i++)
                palette.set(i & 15, i >> 8, (i >> 4) & 15, storage.get(i & 15, i >> 8, (i >> 4) & 15));
            Field data = ExtendedBlockStorage.class.getDeclaredField("data");
            data.setAccessible(true);
            data.set(storage, palette);
            return palette;
        }

        @Override
        public IBlockState getBlockState(BlockPos pos) {
            Chunk chunk = chunkProvider.getLoadedChunk(pos.getX() >> 4, pos.getZ() >> 4);
            return chunk == null ? Blocks.AIR.getDefaultState() : chunk.getBlockState(pos);
        }

        @Override
        public WorldType getWorldType() {
            return WorldType.DEFAULT;
        }

        @Override
        public int getHeight() {
            return 256;
        }

        @Override
        protected IChunkProvider createChunkProvider() {
            return chunkProvider;
        }

        @Override
        protected boolean isChunkLoaded(int x, int z, boolean allowEmpty) {
            return chunkProvider.getLoadedChunk(x, z) != null;
        }

    }

    private static class TestPalette extends BlockStateContainer implements MiningSectionPalette {

        @Override
        public void set(int x, int y, int z, IBlockState state) {
            super.set(x, y, z, state);
            Harvest.paletteChanged(this);
        }

        @Override
        public IBlockStatePalette nin$getPalette() {
            return palette;
        }

    }

    private static class LoadedChunks extends ChunkProviderServer {

        private final Map<Long, Chunk> chunks = new HashMap<>();

        LoadedChunks() {
            super(null, null, null);
        }

        @Override
        public Chunk getLoadedChunk(int x, int z) {
            return chunks.get(columnKey(x, z));
        }

        @Override
        public Chunk provideChunk(int x, int z) {
            throw new AssertionError("search requested a chunk load: " + x + ", " + z);
        }

    }

    private static long columnKey(int x, int z) {
        return ((long) x << 32) | (z & 0xffffffffL);
    }

}
