package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.misc.GabaAna.Search;
import dev.felnull.mekanismtweaks.misc.GabaAna.Search.Candidate;
import dev.felnull.mekanismtweaks.misc.GabaAna.Search.OreNames;
import dev.felnull.mekanismtweaks.misc.mixin.BlockSilkTouchDrop;
import mekanism.api.Coord4D;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemShears;
import net.minecraft.item.ItemStack;
import net.minecraft.launchwrapper.LaunchClassLoader;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.IShearable;
import net.minecraftforge.fml.common.asm.transformers.deobf.FMLDeobfuscatingRemapper;
import net.minecraftforge.fml.common.patcher.ClassPatchManager;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;

/**
 * What one vein search knows of blocks: each block state's values, kept for the search where its block's code reads only the state for them, and the
 * classes' relations. Placed holds a block found at a position, for the next link in a vein.
 */
public final class BlockInfo {

    private static final Field BLOCK_RANDOM = field(Block.class, "RANDOM"); // Forge's, which grass drops seeds by.
    private static final Field SEED = field(Random.class, "seed");
    private static final Field NEXT_GAUSSIAN = field(Random.class, "nextNextGaussian");
    private static final Field HAVE_NEXT_GAUSSIAN = field(Random.class, "haveNextNextGaussian");

    private final World world;
    private final EntityPlayer player;
    private final RayTraceResult hit;
    private final boolean extended, expansion, silkTouch, shears;
    private final ItemStack shearsStack;
    private final Map<IBlockState, State> states = new IdentityHashMap<>();
    private final Map<Class<?>, Code> codes = new IdentityHashMap<>();
    private final Map<Class<?>, Map<String, Boolean>> scans = new IdentityHashMap<>();
    private final VeinProfile profile = GabaAna.profile();
    private final Map<Class<?>, Map<Class<?>, Boolean>> families = new IdentityHashMap<>();

    public BlockInfo(World world, EntityPlayer player, ItemStack tool, RayTraceResult hit, GabaAna settings, boolean extended) {
        this.world = world;
        this.player = player;
        this.hit = hit;
        this.extended = extended;
        expansion = settings.expands(extended);
        silkTouch = EnchantmentHelper.getEnchantmentLevel(Enchantments.SILK_TOUCH, tool) > 0;
        shears = tool.getItem() instanceof ItemShears || tool.getItem().getToolClasses(tool).contains("shears");
        shearsStack = shears ? tool : new ItemStack(Items.SHEARS);
    }

    public State state(IBlockState state) {
        return states.computeIfAbsent(state, State::new);
    }

    public State knownState(IBlockState state) {
        return states.get(state);
    }

    public ItemStack pick(IBlockState state, BlockPos pos) {
        State info = state(state);
        if (info.pick != null) return info.pick;
        ItemStack pick = state.getBlock().getPickBlock(state, hit, world, pos, player);
        if (info.sharedPick) info.pick = pick;
        return pick;
    }

    public boolean canSharePick(IBlockState state) {
        return state(state).sharedPick;
    }

    public float hardness(IBlockState state, BlockPos pos) {
        State info = state(state);
        if (info.hardness != null) return info.hardness;
        float hardness = state.getBlockHardness(world, pos);
        if (info.sharedHardness) info.hardness = hardness;
        return hardness;
    }

    public boolean canShareComparison(IBlockState state, BlockPos pos, ItemStack pickBlock) {
        State info = state(state);
        if (!info.sharedPick || !info.sharedHardness) return false;
        if (!extended) return true;
        if (!info.sharedSound || !info.sharedNormal) return false;
        if (expansion) return info.sharedColor; // Expansion compares the normal drop.
        ItemStack normal = normal(info, state, pos);
        boolean checkUncollectible = hasDrop(normal) ? solid(normal) : state.getMaterial().isSolid();
        return canShareHarvest(state, info, checkProtection(checkUncollectible, dropsSelfNormally(info, normal, pickBlock)));
    }

    public Candidate<Placed> inspect(Search<Placed> search, Coord4D coordinate, IBlockState state) {
        State info = state(state);
        Candidate<Placed> cached = search.cachedState(info);
        if (cached != null) return cached;

        BlockPos pos = coordinate.getPos();
        float hardness = hardness(state, pos);
        if (hardness < 0) return info.sharedHardness ? search.rememberState(info, Candidate.skip()) : Candidate.skip();
        ItemStack pick = pick(state, pos);
        boolean share = canShareComparison(state, pos, pick);
        OreNames ores = search.ores(pick);
        if (!extended && ores.isEmpty()) return share ? search.rememberState(info, Candidate.skip()) : Candidate.skip();

        Placed placed = new Placed(pos, state, pick, hardness);
        Predicate<Coord4D> current = search.minesDuringSearch() ? position -> {
            BlockPos target = position.getPos();
            if (!world.isBlockLoaded(target) || world.getBlockState(target) != state) return false;
            keep(placed);
            return true;
        } : null;
        Candidate<Placed> candidate = new Candidate<>(null, ores, placed, state, current);
        return share ? search.rememberState(info, candidate) : candidate;
    }

    /** What harvesting the block yields, by the tool's shears or Silk Touch, or its normal drop under GabaAnaExpansion. */
    public ItemStack harvest(IBlockState state, BlockPos pos) {
        State info = state(state);
        ItemStack normal = normal(info, state, pos);
        if (expansion) return normal;
        ItemStack silk = silkTouch ? silk(info, state, pos) : null;
        ItemStack sheared = shears && state.getBlock() instanceof IShearable ? shear((IShearable) state.getBlock(), pos) : null;
        return harvested(normal, silk, sheared);
    }

    public Result describe(IBlockState state, BlockPos pos, ItemStack pickBlock) {
        State info = state(state);
        if (info.result != null && (expansion || info.ownItem != null || ItemStack.areItemsEqual(info.resultPick, pickBlock))) return info.result;
        ItemStack normal = normal(info, state, pos);
        if (expansion) {
            Result result = new Result(normal, false, false, false, false, false);
            if (info.sharedNormal) info.result = result;
            return result;
        }

        boolean hasNormal = hasDrop(normal);
        boolean checkUncollectible = hasNormal ? solid(normal) : state.getMaterial().isSolid();
        boolean dropsSelfNormally = dropsSelfNormally(info, normal, pickBlock);
        boolean checkProtection = checkProtection(checkUncollectible, dropsSelfNormally);
        ItemStack silk = silkTouch || checkProtection ? silk(info, state, pos) : null;
        ItemStack sheared = (shears || checkProtection) && state.getBlock() instanceof IShearable
                ? shear((IShearable) state.getBlock(), pos) : null;
        boolean silkHarvest = silk != null && !sameDrop(normal, silk);
        boolean shearHarvest = sheared != null && !sameDrop(normal, sheared);
        boolean uncollectible = checkUncollectible && !hasNormal && !hasDrop(silk) && !hasDrop(sheared);
        if (hasNormal && checkUncollectible && !dropsSelfNormally)
            uncollectible = info.ownItem == null ? !silkHarvest && !shearHarvest
                    : !dropsOwnBlock(info.ownItem, silk) && !dropsOwnBlock(info.ownItem, sheared);
        Result result = new Result(harvested(normal, silk, sheared), state.isFullBlock(), uncollectible,
                silkHarvest, shearHarvest, shears && sheared != null);
        if (info.sharedNormal && canShareHarvest(state, info, checkProtection)) {
            info.resultPick = pickBlock;
            info.result = result;
        }
        return result;
    }

    /** Keeps what a placed block's next link compares, before the block is harvested. */
    public void keep(Placed block) {
        if (!extended) return;
        sound(block);
        if (expansion) color(block);
        drops(block);
    }

    /** What a vein links blocks of the same kind by. */
    public Object kind(Placed block) {
        if (!extended) return state(block.state);
        keep(block);
        return new Kind(block);
    }

    /** Vein checks the Ore Dictionary. Extended mode also compares the blocks and keeps different harvests apart. */
    public boolean links(Placed from, Placed to, boolean sameOreDict) {
        if (!extended) return sameOreDict;
        if (!expansion && state(from.state).hasTileEntity != state(to.state).hasTileEntity) return false;
        Result fromDrops = drops(from), toDrops = drops(to);
        if (!canConnect(fromDrops, toDrops)) return false;
        if (sameOreDict || matches(fromDrops, toDrops)
                || from.hardness == to.hardness && sound(from) == sound(to) && sameFamily(from.state.getBlock().getClass(), to.state.getBlock().getClass())) return true;
        return expansion && (from.state.getMaterial() == to.state.getMaterial()
                || sound(from) == sound(to) && (color(from) == color(to)
                || from.state.getMaterial().getMaterialMapColor() == to.state.getMaterial().getMaterialMapColor()));
    }

    public boolean canConnect(Result from, Result to) {
        if (!extended || expansion) return true;
        if (from.uncollectible != to.uncollectible) return false;
        if ((from.usesShears && from.shearSensitive) != (to.usesShears && to.shearSensitive)) return false;
        return !silkTouch || (!from.usesShears && from.silkSensitive) == (!to.usesShears && to.silkSensitive);
    }

    public boolean matches(Result from, Result to) {
        return from.item != null && from.item == to.item && from.damage == to.damage
                && (expansion || from.fullBlock == to.fullBlock);
    }

    /** Whether two drops are the same item and metadata, or both nothing. */
    public static boolean sameDrop(ItemStack first, ItemStack second) {
        if (first.isEmpty() && second.isEmpty()) return true;
        return ItemStack.areItemsEqual(first, second);
    }

    public static boolean sameVariant(ItemStack first, ItemStack second) {
        return !first.isEmpty() && ItemStack.areItemsEqual(first, second);
    }

    private SoundType sound(Placed block) {
        if (block.sound != null) return block.sound;
        State info = state(block.state);
        if (info.sound != null) return block.sound = info.sound;
        block.sound = block.state.getBlock().getSoundType(block.state, world, block.pos, player);
        if (info.sharedSound) info.sound = block.sound;
        return block.sound;
    }

    private MapColor color(Placed block) {
        if (block.color != null) return block.color;
        State info = state(block.state);
        if (info.color != null) return block.color = info.color;
        block.color = block.state.getMapColor(world, block.pos);
        if (info.sharedColor) info.color = block.color;
        return block.color;
    }

    private Result drops(Placed block) {
        if (block.drops == null) block.drops = describe(block.state, block.pos, block.pick);
        return block.drops;
    }

    private boolean sameFamily(Class<?> from, Class<?> to) {
        if (from == Block.class || to == Block.class) return false;
        return families.computeIfAbsent(from, key -> new IdentityHashMap<>()).computeIfAbsent(to, type -> {
            Class<?> parent = from.getSuperclass(), otherParent = type.getSuperclass();
            return parent == Block.class || otherParent == Block.class
                    ? from.isAssignableFrom(type) || type.isAssignableFrom(from)
                    : parent.isAssignableFrom(otherParent) || otherParent.isAssignableFrom(parent);
        });
    }

    private ItemStack harvested(ItemStack normal, ItemStack silk, ItemStack sheared) {
        return shears && sheared != null ? sheared : silkTouch && silk != null ? silk : normal;
    }

    private boolean checkProtection(boolean checkUncollectible, boolean dropsSelfNormally) {
        return checkUncollectible && (silkTouch || shears || !dropsSelfNormally);
    }

    private static boolean hasDrop(ItemStack drop) {
        return drop != null && !drop.isEmpty();
    }

    private static boolean dropsSelfNormally(State info, ItemStack normal, ItemStack pickBlock) {
        return info.ownItem == null ? sameVariant(normal, pickBlock) : dropsOwnBlock(info.ownItem, normal);
    }

    private static boolean dropsOwnBlock(Item ownItem, ItemStack drop) {
        if (drop == null) return false;
        Item dropped = drop.getItem();
        if (dropped == ownItem) return true;
        if (!(ownItem instanceof ItemBlock) || !(dropped instanceof ItemBlock)) return false;
        Class<?> ownClass = Block.getBlockFromItem(ownItem).getClass();
        return ownClass != Block.class && ownClass == Block.getBlockFromItem(dropped).getClass();
    }

    private boolean canShareHarvest(IBlockState state, State info, boolean checkProtection) {
        return (!(silkTouch || checkProtection) || info.sharedSilk)
                && (!(shears || checkProtection) || !(state.getBlock() instanceof IShearable));
    }

    private ItemStack silk(State info, IBlockState state, BlockPos pos) {
        Block block = state.getBlock();
        boolean canSilk = info.canSilk != null ? info.canSilk : block.canSilkHarvest(world, pos, state, player);
        if (info.sharedSilk) info.canSilk = canSilk;
        if (canSilk && info.silk == null) info.silk = ((BlockSilkTouchDrop) block).nin$getSilkTouchDrop(state);
        return canSilk ? info.silk : null;
    }

    private ItemStack shear(IShearable block, BlockPos pos) {
        if (!block.isShearable(shearsStack, world, pos)) return null;
        List<ItemStack> drops = block.onSheared(shearsStack, world, pos, 0);
        return drops.isEmpty() ? ItemStack.EMPTY : drops.get(0);
    }

    /** The first of the block's drops without fortune, as dropBlockAsItem takes them. */
    private ItemStack normal(State info, IBlockState state, BlockPos pos) {
        if (info.normal != null) return info.normal;
        List<ItemStack> dropped;
        try {
            Seeded worldRandom = new Seeded(world.rand), blockRandom = new Seeded((Random) BLOCK_RANDOM.get(null));
            try {
                dropped = state.getBlock().getDrops(world, pos, state, 0);
            } finally { // The randoms go on as if not called.
                worldRandom.restore();
                blockRandom.restore();
            }
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }

        ItemStack normal = dropped.isEmpty() ? ItemStack.EMPTY : dropped.get(0);
        if (info.sharedNormal) info.normal = normal;
        return normal;
    }

    private boolean solid(ItemStack normal) {
        Item item = normal.getItem();
        return !expansion && item instanceof ItemBlock
                && ((ItemBlock) item).getBlock().getStateFromMeta(normal.getMetadata()).getMaterial().isSolid();
    }

    private Code code(Class<?> type) {
        return codes.computeIfAbsent(type, Code::new);
    }

    private static Field field(Class<?> owner, String name) {
        try {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException(e);
        }
    }

    /** A block state's values: each kept once found, where the code it comes from reads only the state. */
    public final class State {

        public final boolean hasTileEntity;
        private final boolean sharedPick, sharedHardness, sharedSound, sharedColor, sharedSilk, sharedNormal;
        private final Item ownItem;
        private ItemStack pick, normal, silk, resultPick;
        private Float hardness;
        private SoundType sound;
        private MapColor color;
        private Boolean canSilk;
        private Result result;
        Candidate<?> candidate; // The search's, when it compares only what is shared here.

        private State(IBlockState state) {
            Block base = state.getBlock();
            hasTileEntity = base.hasTileEntity(state);
            Item item = Item.getItemFromBlock(base);
            ownItem = item == Items.AIR ? null : item;
            Code block = code(base.getClass()), stateCode = code(state.getClass());
            sharedPick = block.pick;
            sharedHardness = block.hardness && stateCode.stateHardness;
            sharedSound = block.sound;
            sharedColor = block.color && stateCode.stateColor;
            sharedSilk = block.silk;
            sharedNormal = block.drops;
        }

    }

    /** A block found at a position, with what the next link in a vein compares, kept before it is harvested. */
    public static final class Placed {

        public final BlockPos pos;
        public final IBlockState state;
        public final ItemStack pick;
        public final float hardness;
        private SoundType sound;
        private MapColor color;
        private Result drops;

        public Placed(BlockPos pos, IBlockState state, ItemStack pick, float hardness) {
            this.pos = pos;
            this.state = state;
            this.pick = pick;
            this.hardness = hardness;
        }

    }

    /** Placed blocks a vein links alike. */
    public static final class Kind {

        private final IBlockState state;
        private final int hardness;
        private final SoundType sound;
        private final MapColor color;
        private final Result drops;
        private final int hash;

        private Kind(Placed block) {
            state = block.state;
            hardness = Float.floatToIntBits(block.hardness);
            sound = block.sound;
            color = block.color;
            drops = block.drops;
            int value = 31 * System.identityHashCode(state) + hardness;
            value = 31 * value + System.identityHashCode(sound);
            value = 31 * value + System.identityHashCode(color);
            hash = 31 * value + drops.hashCode();
        }

        @Override
        public boolean equals(Object object) {
            if (this == object) return true;
            if (!(object instanceof Kind)) return false;
            Kind other = (Kind) object;
            return state == other.state && hardness == other.hardness && sound == other.sound
                    && color == other.color && drops.equals(other.drops);
        }

        @Override
        public int hashCode() {
            return hash;
        }

    }

    public static final class Result {

        private final Item item;
        private final int damage;
        private final boolean fullBlock, uncollectible, silkSensitive, shearSensitive, usesShears;

        private Result(ItemStack drop, boolean fullBlock, boolean uncollectible, boolean silkSensitive, boolean shearSensitive, boolean usesShears) {
            item = drop.isEmpty() ? null : drop.getItem();
            damage = item == null ? 0 : drop.getItemDamage();
            this.fullBlock = fullBlock;
            this.uncollectible = uncollectible;
            this.silkSensitive = silkSensitive;
            this.shearSensitive = shearSensitive;
            this.usesShears = usesShears;
        }

        @Override
        public boolean equals(Object object) {
            if (this == object) return true;
            if (!(object instanceof Result)) return false;
            Result other = (Result) object;
            return item == other.item && damage == other.damage && fullBlock == other.fullBlock
                    && uncollectible == other.uncollectible && silkSensitive == other.silkSensitive
                    && shearSensitive == other.shearSensitive && usesShears == other.usesShears;
        }

        @Override
        public int hashCode() {
            int flags = (fullBlock ? 1 : 0) | (uncollectible ? 2 : 0) | (silkSensitive ? 4 : 0)
                    | (shearSensitive ? 8 : 0) | (usesShears ? 16 : 0);
            return (31 * System.identityHashCode(item) + damage) * 31 + flags;
        }

    }

    /** Which of a block or state class's values read only the state: where it keeps Block's (or the state's) own code, which does, or its override never loads its world, position or ray trace. */
    private final class Code {

        private final boolean pick, hardness, sound, color, silk, drops, stateHardness, stateColor;

        private Code(Class<?> type) {
            Class<?> state = BlockStateContainer.StateImplementation.class;
            boolean block = Block.class.isAssignableFrom(type), stateClass = state.isAssignableFrom(type);
            Method pickBlock = block ? method(type, Block.class, "getPickBlock", "getPickBlock", IBlockState.class, RayTraceResult.class, World.class, BlockPos.class, EntityPlayer.class) : null;
            // Block's own Pick Block asks getItem.
            pick = block && (pickBlock.getDeclaringClass() != Block.class ? readsState(pickBlock, Block.class)
                    : readsState(method(type, Block.class, "getItem", "func_185473_a", World.class, BlockPos.class, IBlockState.class), Block.class));
            hardness = block && readsState(method(type, Block.class, "getBlockHardness", "func_176195_g", IBlockState.class, World.class, BlockPos.class), Block.class);
            sound = block && readsState(method(type, Block.class, "getSoundType", "getSoundType", IBlockState.class, World.class, BlockPos.class, Entity.class), Block.class);
            color = block && readsState(method(type, Block.class, "getMapColor", "func_180659_g", IBlockState.class, IBlockAccess.class, BlockPos.class), Block.class);
            silk = block && readsState(method(type, Block.class, "canSilkHarvest", "canSilkHarvest", World.class, BlockPos.class, IBlockState.class, EntityPlayer.class), Block.class);
            drops = block && readsState(method(type, Block.class, "getDrops", "getDrops", IBlockAccess.class, BlockPos.class, IBlockState.class, int.class), Block.class)
                    && readsState(method(type, Block.class, "getDrops", "getDrops", NonNullList.class, IBlockAccess.class, BlockPos.class, IBlockState.class, int.class), Block.class);
            stateHardness = stateClass && readsState(method(type, state, "getBlockHardness", "func_185887_b", World.class, BlockPos.class), state);
            stateColor = stateClass && readsState(method(type, state, "getMapColor", "func_185909_g", IBlockAccess.class, BlockPos.class), state);
        }

    }

    /** Whether the method reads only the state: base's own, or an override that never loads its world, position or ray trace. */
    private boolean readsState(Method method, Class<?> base) {
        if (method == null) return false;
        if (method.getDeclaringClass() == base) return true;
        Boolean reads = scan(method.getDeclaringClass()).get(method.getName() + Type.getMethodDescriptor(method));
        return reads != null && !reads;
    }

    /**
     * Whether each method of the class, by its name and descriptor as it runs, loads its world, position or ray trace: read once a search from its code as
     * in its jar with Forge's patches, before Mixins and core mods, and obfuscated for Minecraft's outside development.
     */
    private Map<String, Boolean> scan(Class<?> type) {
        Map<String, Boolean> methods = scans.get(type);
        if (methods != null) return methods;
        long started = profile == null ? 0 : System.nanoTime();
        Map<String, Boolean> found = new HashMap<>();
        byte[] bytes = bytes(type);
        if (bytes != null) {
            String internal = FMLDeobfuscatingRemapper.INSTANCE.unmap(Type.getInternalName(type));
            new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM5) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                    if ((access & (Opcodes.ACC_BRIDGE | Opcodes.ACC_STATIC)) != 0) return null;
                    String runtimeDesc = FMLDeobfuscatingRemapper.INSTANCE.mapMethodDesc(desc);
                    String key = FMLDeobfuscatingRemapper.INSTANCE.mapMethodName(internal, name, desc) + runtimeDesc;
                    boolean[] positional = positional(Type.getArgumentTypes(runtimeDesc));
                    found.put(key, false);
                    return new MethodVisitor(Opcodes.ASM5) {
                        @Override
                        public void visitVarInsn(int opcode, int var) {
                            if (opcode >= Opcodes.ILOAD && opcode <= Opcodes.ALOAD && var < positional.length && positional[var]) found.put(key, true);
                        }
                    };
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        scans.put(type, found);
        if (profile != null) {
            profile.codeNanos += System.nanoTime() - started;
            profile.codeClasses++;
        }
        return found;
    }

    /** Which local slots of a method's parameters hold a world, position or ray trace. */
    private static boolean[] positional(Type[] parameters) {
        boolean[] positional = new boolean[1 + 2 * parameters.length];
        int slot = 1;
        for (Type parameter : parameters) {
            String name = parameter.getClassName();
            positional[slot] = name.equals(World.class.getName()) || name.equals(IBlockAccess.class.getName()) || name.equals(BlockPos.class.getName())
                    || name.equals(RayTraceResult.class.getName());
            slot += parameter.getSize();
        }
        return positional;
    }

    private static Method method(Class<?> type, Class<?> base, String name, String srgName, Class<?>... parameters) {
        try {
            return type.getMethod(base.getMethod(name, parameters).getName(), parameters);
        } catch (NoSuchMethodException devNameMissing) {
            try {
                return type.getMethod(base.getMethod(srgName, parameters).getName(), parameters);
            } catch (NoSuchMethodException srgNameMissing) {
                return null;
            }
        }
    }

    /** The class's bytes as in its jar with Forge's patches. */
    private static byte[] bytes(Class<?> type) {
        String name = FMLDeobfuscatingRemapper.INSTANCE.unmap(Type.getInternalName(type));
        ClassLoader loader = type.getClassLoader();
        try {
            if (loader instanceof LaunchClassLoader) return ClassPatchManager.INSTANCE.getPatchedResource(name.replace('/', '.'), type.getName(), (LaunchClassLoader) loader);
            if (loader == null) return null;
            try (InputStream in = loader.getResourceAsStream(name + ".class")) {
                if (in == null) return null;
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                for (int read; (read = in.read(buffer)) > 0; ) out.write(buffer, 0, read);
                return out.toByteArray();
            }
        } catch (IOException e) {
            return null;
        }
    }

    /** A random seeded by 1 until restored as it was, for a state to drop the same each time: gravel always gravel. */
    private static final class Seeded {

        private final Random random;
        private final long seed;
        private final double gaussian;
        private final boolean hasGaussian;

        private Seeded(Random random) throws IllegalAccessException {
            this.random = random;
            seed = ((AtomicLong) SEED.get(random)).get();
            gaussian = NEXT_GAUSSIAN.getDouble(random);
            hasGaussian = HAVE_NEXT_GAUSSIAN.getBoolean(random);
            random.setSeed(1L);
        }

        private void restore() throws IllegalAccessException {
            ((AtomicLong) SEED.get(random)).set(seed);
            NEXT_GAUSSIAN.setDouble(random, gaussian);
            HAVE_NEXT_GAUSSIAN.setBoolean(random, hasGaussian);
        }

    }

}
