package dev.felnull.mekanismtweaks.misc;

import cpw.mods.fml.common.asm.transformers.deobf.FMLDeobfuscatingRemapper;
import cpw.mods.fml.common.patcher.ClassPatchManager;
import dev.felnull.mekanismtweaks.misc.GabaAna.Search.Candidate;
import dev.felnull.mekanismtweaks.misc.mixin.BlockSilkTouchDrop;
import mekanism.api.Coord4D;
import net.minecraft.block.Block;
import net.minecraft.block.material.MapColor;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemShears;
import net.minecraft.item.ItemStack;
import net.minecraft.launchwrapper.LaunchClassLoader;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.IShearable;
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

/**
 * What one vein search knows of blocks: each block state's values, kept for the search where its block's code reads only the state for them, and the
 * classes' relations. Placed holds a block found at a position, for the next link in a vein.
 */
public final class BlockInfo {

    private static final ItemStack EMPTY = new ItemStack((Item) null, 0, 0); // Nothing, which 1.7.10 otherwise tells by null.
    private static final boolean HAS_GET_ITEM = method(Block.class, Block.class, "getItem", "func_149694_d", World.class, int.class, int.class, int.class) != null; // Stripped on dedicated servers.
    private static final Field SEED = field(Random.class, "seed");
    private static final Field NEXT_GAUSSIAN = field(Random.class, "nextNextGaussian");
    private static final Field HAVE_NEXT_GAUSSIAN = field(Random.class, "haveNextNextGaussian");

    private final World world;
    private final EntityPlayer player;
    private final MovingObjectPosition hit;
    private final boolean extended, expansion, silkTouch, shears;
    private final ItemStack shearsStack;
    private final Map<Block, State[]> states = new IdentityHashMap<>(); // By metadata.
    private final Map<Class<?>, Code> codes = new IdentityHashMap<>();
    private final Map<Class<?>, Map<String, Boolean>> scans = new IdentityHashMap<>();
    private final VeinProfile profile = GabaAna.profile();
    private final Map<Class<?>, Map<Class<?>, Boolean>> families = new IdentityHashMap<>();

    public BlockInfo(World world, EntityPlayer player, ItemStack tool, MovingObjectPosition hit, GabaAna settings, boolean extended) {
        this.world = world;
        this.player = player;
        this.hit = hit;
        this.extended = extended;
        expansion = settings.expands(extended);
        silkTouch = EnchantmentHelper.getEnchantmentLevel(Enchantment.silkTouch.effectId, tool) > 0;
        shears = tool.getItem() instanceof ItemShears || tool.getItem().getToolClasses(tool).contains("shears");
        shearsStack = shears ? tool : new ItemStack(Items.shears);
    }

    public State state(Block block, int meta) {
        State[] metas = states.computeIfAbsent(block, key -> new State[16]);
        if (metas[meta] == null) metas[meta] = new State(block, meta);
        return metas[meta];
    }

    public ItemStack pick(Block block, int meta, int x, int y, int z) {
        State info = state(block, meta);
        if (info.pick != null) return info.pick;
        ItemStack pick = pickBlock(block, x, y, z);
        if (info.sharedPick) info.pick = pick;
        return pick;
    }

    public boolean canShareHardness(Block block, int meta) {
        return state(block, meta).sharedHardness;
    }

    public float hardness(Block block, int meta, int x, int y, int z) {
        State info = state(block, meta);
        if (info.hardness != null) return info.hardness;
        float hardness = block.getBlockHardness(world, x, y, z);
        if (info.sharedHardness) info.hardness = hardness;
        return hardness;
    }

    public boolean canShareComparison(Block block, int meta, int x, int y, int z, ItemStack pickBlock) {
        State info = state(block, meta);
        if (!info.sharedPick || !info.sharedHardness) return false;
        if (!extended) return true;
        if (!info.sharedNormal) return false;
        if (expansion) return true; // Expansion compares the normal drop.
        ItemStack normal = normal(info, block, meta, x, y, z);
        boolean checkUncollectible = hasDrop(normal) ? solid(normal) : block.getMaterial().isSolid();
        return canShareHarvest(block, info, checkProtection(checkUncollectible, dropsSelfNormally(info, normal, pickBlock)));
    }

    /** What harvesting the block yields, by the tool's shears or Silk Touch, or its normal drop under GabaAnaExpansion. */
    public ItemStack harvest(Block block, int meta, int x, int y, int z) {
        State info = state(block, meta);
        ItemStack normal = normal(info, block, meta, x, y, z);
        if (expansion) return normal;
        ItemStack silk = silkTouch ? silk(info, block, meta, x, y, z) : null;
        ItemStack sheared = shears && block instanceof IShearable ? shear((IShearable) block, x, y, z) : null;
        return harvested(normal, silk, sheared);
    }

    public Result describe(Block block, int meta, int x, int y, int z, ItemStack pickBlock) {
        State info = state(block, meta);
        if (info.result != null && (expansion || info.ownItem != null || sameVariant(info.resultPick, pickBlock))) return info.result;
        ItemStack normal = normal(info, block, meta, x, y, z);
        if (expansion) {
            Result result = new Result(normal, false, false, false, false, false);
            if (info.sharedNormal) info.result = result;
            return result;
        }

        boolean hasNormal = hasDrop(normal);
        boolean checkUncollectible = hasNormal ? solid(normal) : block.getMaterial().isSolid();
        boolean dropsSelfNormally = dropsSelfNormally(info, normal, pickBlock);
        boolean checkProtection = checkProtection(checkUncollectible, dropsSelfNormally);
        ItemStack silk = silkTouch || checkProtection ? silk(info, block, meta, x, y, z) : null;
        ItemStack sheared = (shears || checkProtection) && block instanceof IShearable
                ? shear((IShearable) block, x, y, z) : null;
        boolean silkHarvest = silk != null && !sameDrop(normal, silk);
        boolean shearHarvest = sheared != null && !sameDrop(normal, sheared);
        boolean uncollectible = checkUncollectible && !hasNormal && !hasDrop(silk) && !hasDrop(sheared);
        if (hasNormal && checkUncollectible && !dropsSelfNormally)
            uncollectible = info.ownItem == null ? !silkHarvest && !shearHarvest
                    : !dropsOwnBlock(info.ownItem, silk) && !dropsOwnBlock(info.ownItem, sheared);
        Result result = new Result(harvested(normal, silk, sheared), block.isOpaqueCube(), uncollectible,
                silkHarvest, shearHarvest, shears && sheared != null);
        if (info.sharedNormal && canShareHarvest(block, info, checkProtection)) {
            info.resultPick = pickBlock;
            info.result = result;
        }
        return result;
    }

    /** Keeps what a placed block's next link compares, before the block is harvested. */
    public void keep(Placed block) {
        if (!extended) return;
        drops(block);
    }

    /** What a vein links blocks of the same kind by. */
    public Object kind(Placed block) {
        if (!extended) return state(block.block, block.meta);
        keep(block);
        return new Kind(block);
    }

    /** Vein checks the Ore Dictionary. Extended mode also compares the blocks and keeps different harvests apart. */
    public boolean links(Placed from, Placed to, boolean sameOreDict) {
        if (!extended) return sameOreDict;
        if (!expansion && state(from.block, from.meta).hasTileEntity != state(to.block, to.meta).hasTileEntity) return false;
        Result fromDrops = drops(from), toDrops = drops(to);
        if (!canConnect(fromDrops, toDrops)) return false;
        if (sameOreDict || matches(fromDrops, toDrops)
                || from.hardness == to.hardness && from.block.stepSound == to.block.stepSound && sameFamily(from.block.getClass(), to.block.getClass())) return true;
        return expansion && (from.block.getMaterial() == to.block.getMaterial()
                || from.block.stepSound == to.block.stepSound && (from.block.getMapColor(from.meta) == to.block.getMapColor(to.meta)
                || from.block.getMaterial().getMaterialMapColor() == to.block.getMaterial().getMaterialMapColor()));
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
        return first.isItemEqual(second); // Nothing has no item.
    }

    public static boolean sameVariant(ItemStack first, ItemStack second) {
        return first != null && second != null && first.isItemEqual(second);
    }

    private Result drops(Placed block) {
        if (block.drops == null) block.drops = describe(block.block, block.meta, block.pos.xCoord, block.pos.yCoord, block.pos.zCoord, block.pick);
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

    private ItemStack pickBlock(Block block, int x, int y, int z) {
        if (HAS_GET_ITEM || code(block.getClass()).pick != null) return block.getPickBlock(hit, world, x, y, z, player);
        // FML strips the default getItem on dedicated 1.7.10 servers.
        Item item = Item.getItemFromBlock(block);
        return item == null ? null : new ItemStack(item, 1, damageBlock(block, item).getDamageValue(world, x, y, z));
    }

    private static Block damageBlock(Block block, Item item) {
        return item instanceof ItemBlock && !block.isFlowerPot() ? Block.getBlockFromItem(item) : block;
    }

    private ItemStack harvested(ItemStack normal, ItemStack silk, ItemStack sheared) {
        return shears && sheared != null ? sheared : silkTouch && silk != null ? silk : normal;
    }

    private boolean checkProtection(boolean checkUncollectible, boolean dropsSelfNormally) {
        return checkUncollectible && (silkTouch || shears || !dropsSelfNormally);
    }

    private static boolean hasDrop(ItemStack drop) {
        return drop != null && drop.getItem() != null && drop.stackSize > 0;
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

    private boolean canShareHarvest(Block block, State info, boolean checkProtection) {
        return (!(silkTouch || checkProtection) || info.sharedSilk)
                && (!(shears || checkProtection) || !(block instanceof IShearable));
    }

    private ItemStack silk(State info, Block block, int meta, int x, int y, int z) {
        boolean canSilk = info.canSilk != null ? info.canSilk : block.canSilkHarvest(world, player, x, y, z, meta);
        if (info.sharedSilk) info.canSilk = canSilk;
        if (canSilk && info.silk == null) info.silk = orEmpty(((BlockSilkTouchDrop) block).nin$getSilkTouchDrop(meta));
        return canSilk ? info.silk : null;
    }

    private ItemStack shear(IShearable block, int x, int y, int z) {
        if (!block.isShearable(shearsStack, world, x, y, z)) return null;
        List<ItemStack> drops = block.onSheared(shearsStack, world, x, y, z, 0);
        return drops.isEmpty() ? EMPTY : orEmpty(drops.get(0));
    }

    /** The first of the block's drops without fortune, as dropBlockAsItem takes them. */
    private ItemStack normal(State info, Block block, int meta, int x, int y, int z) {
        if (info.normal != null) return info.normal;
        List<ItemStack> dropped;
        try {
            Seeded worldRandom = new Seeded(world.rand);
            try {
                dropped = block.getDrops(world, x, y, z, meta, 0);
            } finally { // The random goes on as if not called.
                worldRandom.restore();
            }
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }

        ItemStack normal = dropped.isEmpty() ? EMPTY : orEmpty(dropped.get(0));
        if (info.sharedNormal) info.normal = normal;
        return normal;
    }

    private boolean solid(ItemStack normal) {
        Item item = normal.getItem();
        return !expansion && item instanceof ItemBlock && Block.getBlockFromItem(item).getMaterial().isSolid();
    }

    private static ItemStack orEmpty(ItemStack stack) {
        return stack != null ? stack : EMPTY;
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
        private final boolean sharedPick, sharedHardness, sharedSilk, sharedNormal;
        private final Item ownItem;
        private ItemStack pick, normal, silk, resultPick;
        private Float hardness;
        private Boolean canSilk;
        private Result result;
        Candidate<?> candidate; // The search's, when it compares only what is shared here.

        private State(Block block, int meta) {
            hasTileEntity = block.hasTileEntity(meta);
            Code code = code(block.getClass());
            Item item = Item.getItemFromBlock(block);
            ownItem = item;
            // Block's own Pick Block asks getItem and the item's block's getDamageValue, whose own passes the position's metadata to damageDropped.
            sharedPick = code.pick != null ? code.pick : code.item && code(damageBlock(block, item).getClass()).damageValue;
            sharedHardness = code.hardness;
            sharedSilk = code.silk;
            sharedNormal = code.drops;
        }

    }

    /** A block found at a position, with what the next link in a vein compares, kept before it is harvested. */
    public static final class Placed {

        public final Coord4D pos;
        public final Block block;
        public final int meta;
        public final ItemStack pick;
        public final float hardness;
        private Result drops;

        public Placed(Coord4D pos, Block block, int meta, ItemStack pick, float hardness) {
            this.pos = pos;
            this.block = block;
            this.meta = meta;
            this.pick = pick;
            this.hardness = hardness;
        }

    }

    /** Placed blocks a vein links alike. */
    public static final class Kind {

        private final Block block;
        private final int meta, hardness;
        private final Result drops;
        private final int hash;

        private Kind(Placed placed) {
            block = placed.block;
            meta = placed.meta;
            hardness = Float.floatToIntBits(placed.hardness);
            drops = placed.drops;
            int value = 31 * (31 * System.identityHashCode(block) + meta) + hardness;
            hash = 31 * value + drops.hashCode();
        }

        @Override
        public boolean equals(Object object) {
            if (this == object) return true;
            if (!(object instanceof Kind)) return false;
            Kind other = (Kind) object;
            return block == other.block && meta == other.meta && hardness == other.hardness && drops.equals(other.drops);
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
            item = drop.getItem();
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

    /** Which of a block class's values read only the state: where it keeps Block's own code, which does, or its override never loads its world, position or ray trace. */
    private final class Code {

        private final Boolean pick; // An override's, or null where Block's own asks getItem and getDamageValue.
        private final boolean item, damageValue, hardness, silk, drops;

        private Code(Class<?> type) {
            Method full = method(type, Block.class, "getPickBlock", "getPickBlock", MovingObjectPosition.class, World.class, int.class, int.class, int.class, EntityPlayer.class);
            Method plain = method(type, Block.class, "getPickBlock", "getPickBlock", MovingObjectPosition.class, World.class, int.class, int.class, int.class);
            pick = full.getDeclaringClass() != Block.class ? Boolean.valueOf(readsState(full, Block.class))
                    : plain.getDeclaringClass() != Block.class ? Boolean.valueOf(readsState(plain, Block.class)) : null;
            item = !HAS_GET_ITEM || readsState(method(type, Block.class, "getItem", "func_149694_d", World.class, int.class, int.class, int.class), Block.class);
            damageValue = readsState(method(type, Block.class, "getDamageValue", "func_149643_k", World.class, int.class, int.class, int.class), Block.class);
            hardness = readsState(method(type, Block.class, "getBlockHardness", "func_149712_f", World.class, int.class, int.class, int.class), Block.class);
            silk = readsState(method(type, Block.class, "canSilkHarvest", "canSilkHarvest", World.class, EntityPlayer.class, int.class, int.class, int.class, int.class), Block.class);
            drops = readsState(method(type, Block.class, "getDrops", "getDrops", World.class, int.class, int.class, int.class, int.class, int.class), Block.class);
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

    /** Which local slots of a method's parameters hold a world, the three ints after it, or a ray trace. */
    private static boolean[] positional(Type[] parameters) {
        boolean[] positional = new boolean[1 + 2 * parameters.length];
        int slot = 1, coordinates = 0;
        for (Type parameter : parameters) {
            String name = parameter.getClassName();
            boolean world = name.equals(World.class.getName()) || name.equals(IBlockAccess.class.getName());
            boolean coordinate = parameter.getSort() == Type.INT && coordinates > 0;
            positional[slot] = world || coordinate || name.equals(MovingObjectPosition.class.getName());
            coordinates = world ? 3 : coordinate ? coordinates - 1 : 0;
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
