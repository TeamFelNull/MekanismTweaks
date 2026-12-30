package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.module.OreVisualOverlay;
import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import moremekasuitmodules.client.OreVisualScanClientCache;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ModuleOreVisualEnhancementUnit;
import moremekasuitmodules.common.network.to_client.PacketOreVisualScan.OreEntry;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.ToIntFunction;

/** The ores around a player by the section they are in, each looked through again only once it changes, for scans every tick. */
public final class OreVisualScan {

    private static final OreEntry[] NONE = {};
    private static final int INDEX_BITS = 24;

    private final Long2ObjectMap<Section> sections = new Long2ObjectOpenHashMap<>();

    public static OreVisualScan scan(World world, Collection<Chunk> loaded, BlockPos origin, long radius, ToIntFunction<String> color) {
        long started = System.nanoTime();
        OreVisualScan scan = new OreVisualScan();
        Finder finder = new Finder(world, color);
        for (Chunk chunk : loaded) {
            for (int layers = MiningSections.loadedLayers(world, chunk); layers != 0; layers &= layers - 1) {
                int layer = Integer.numberOfTrailingZeros(layers);
                Section section = new Section(chunk.x, layer, chunk.z, NONE);
                if (section.nearest(origin) > radius * radius) continue;
                section.ores = finder.find(chunk, layer);
                if (section.farthest(origin) > radius * radius)
                    section.ores = Arrays.stream(section.ores).filter(ore -> distance(ore, origin) <= radius * radius).toArray(OreEntry[]::new);
                scan.set(section);
            }
        }
        if (VeinProfile.ENABLED) VeinProfile.oreScan(scan.count(), System.nanoTime() - started);
        return scan;
    }

    public void set(Section section) {
        if (section.ores.length == 0) sections.remove(section.key());
        else sections.put(section.key(), section);
    }

    public Section section(long key) {
        return sections.get(key);
    }

    public Collection<Section> sections() {
        return sections.values();
    }

    public int count() {
        int count = 0;
        for (Section section : sections.values()) count += section.ores.length;
        return count;
    }

    public OreEntry at(BlockPos pos) {
        Section section = sections.get(new BlockPos(pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4).toLong());
        return section == null ? null : section.at(pos);
    }

    /** Those farther than one radius and within the other, the nearest first. */
    public List<OreEntry> between(BlockPos origin, long from, long to) {
        List<OreEntry> ores = new ArrayList<>();
        for (Section section : sections.values()) {
            if (section.nearest(origin) > to * to || section.farthest(origin) <= from * from) continue;
            for (OreEntry ore : section.ores) {
                long distance = distance(ore, origin);
                if (distance > from * from && distance <= to * to) ores.add(ore);
            }
        }
        long[] order = new long[ores.size()];
        for (int i = 0; i < order.length; i++) order[i] = distance(ores.get(i), origin) << INDEX_BITS | i;
        Arrays.sort(order);
        List<OreEntry> sorted = new ArrayList<>(order.length);
        for (long next : order) sorted.add(ores.get((int) next & (1 << INDEX_BITS) - 1));
        return sorted;
    }

    /** Whether every block of the state picks the same item. */
    public static boolean canSharePick(World world, IBlockState state) {
        return new BlockInfo(world, null, ItemStack.EMPTY, null, GabaAna.of(null), false).canSharePick(state);
    }

    private static long distance(OreEntry ore, BlockPos origin) {
        return square(ore.getPos().getX() - origin.getX()) + square(ore.getPos().getY() - origin.getY()) + square(ore.getPos().getZ() - origin.getZ());
    }

    private static long square(long value) {
        return value * value;
    }

    public static final class Section {

        private final int x, y, z;
        private OreEntry[] ores; // In the order of their index.

        public Section(int x, int y, int z, OreEntry[] ores) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.ores = ores;
        }

        public long key() {
            return new BlockPos(x, y, z).toLong();
        }

        public OreEntry[] ores() {
            return ores;
        }

        public OreEntry at(BlockPos pos) {
            int low = 0, high = ores.length - 1, index = index(pos);
            while (low <= high) {
                int middle = low + high >>> 1, found = index(ores[middle].getPos());
                if (found == index) return ores[middle];
                if (found < index) low = middle + 1;
                else high = middle - 1;
            }
            return null;
        }

        private static int index(BlockPos pos) {
            return (pos.getX() & 15) << 8 | (pos.getY() & 15) << 4 | pos.getZ() & 15;
        }

        private long nearest(BlockPos origin) {
            return square(Math.max(0, beyond(x, origin.getX()))) + square(Math.max(0, beyond(y, origin.getY()))) + square(Math.max(0, beyond(z, origin.getZ())));
        }

        private long farthest(BlockPos origin) {
            return square(beyond(x, origin.getX()) + 15) + square(beyond(y, origin.getY()) + 15) + square(beyond(z, origin.getZ()) + 15);
        }

        /** How far the origin is out of the 16 blocks, negative within. Always 15 less than to the far end. */
        private static int beyond(int section, int origin) {
            return Math.max((section << 4) - origin, origin - (section << 4) - 15);
        }

    }

    /** Keeps the ores found in a section until it changes. */
    public interface Storage {

        OreEntry[] nin$ores();

        void nin$ores(OreEntry[] ores);

    }

    private static final class Finder {

        private final World world;
        private final ToIntFunction<String> color;
        private final BlockInfo blocks;
        private final Map<IBlockState, Optional<String>> oreNames = new IdentityHashMap<>();
        private final Map<IBlockState, String> displayNames = new IdentityHashMap<>();

        private Finder(World world, ToIntFunction<String> color) {
            this.world = world;
            this.color = color;
            blocks = new BlockInfo(world, null, ItemStack.EMPTY, null, GabaAna.of(null), false);
        }

        private OreEntry[] find(Chunk chunk, int layer) {
            ExtendedBlockStorage storage = MiningSections.storage(world, chunk, layer);
            if (storage == null) return look(chunk, layer);
            OreEntry[] ores = ((Storage) storage).nin$ores();
            if (ores == null) ((Storage) storage).nin$ores(ores = look(chunk, layer));
            return ores;
        }

        private OreEntry[] look(Chunk chunk, int layer) {
            if (MiningSections.rejectsPalette(world, chunk, layer, oreNames,
                    (known, state) -> state.getBlock() == Blocks.AIR || Optional.empty().equals(known.get(state)), null)) return NONE;
            List<OreEntry> ores = new ArrayList<>();
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int x = chunk.x << 4; x < (chunk.x + 1) << 4; x++)
                for (int y = layer << 4; y < Math.min((layer + 1) << 4, world.getHeight()); y++)
                    for (int z = chunk.z << 4; z < (chunk.z + 1) << 4; z++) {
                        IBlockState state = chunk.getBlockState(pos.setPos(x, y, z));
                        if (state.getBlock() == Blocks.AIR) continue;
                        Optional<String> ore = oreNames.get(state);
                        if (ore == null) {
                            if (state.getBlock().isAir(state, world, pos)) continue;
                            ore = ModuleOreVisualEnhancementUnit.getOreName(world, pos, state);
                            if (blocks.canSharePick(state)) oreNames.put(state, ore);
                        } else if (ore.isPresent() && state.getBlock().isAir(state, world, pos)) continue;
                        if (ore.isPresent()) ores.add(new OreEntry(pos.toImmutable(), ore.get(), displayName(state, pos), color.applyAsInt(ore.get())));
                    }
            return ores.toArray(NONE);
        }

        private String displayName(IBlockState state, BlockPos pos) {
            String known = displayNames.get(state);
            if (known != null) return known;
            ItemStack stack = state.getBlock().getPickBlock(state, null, world, pos, null);
            if (stack.isEmpty()) stack = new ItemStack(state.getBlock(), 1, state.getBlock().damageDropped(state));
            String name = stack.getDisplayName();
            if (blocks.canSharePick(state)) displayNames.put(state, name);
            return name;
        }

    }

    /** The ores of a player's scan, less those mined since. A scan followed by another looks in that one, as its wave may still be on the way. */
    public interface Lookup {

        void nin$scan(OreVisualScan scan);

        OreVisualScan nin$scan();

        void nin$follow(Lookup latest);

        OreEntry nin$at(BlockPos pos);

        /** Also of what was mined since. */
        OreEntry nin$scanned(BlockPos pos);

        /** To tell the player of with all else mined in the tick. */
        void nin$mined(BlockPos pos);

        /** Those since the last time. */
        List<BlockPos> nin$takeMined();

        List<OreEntry> nin$between(BlockPos origin, long from, long to);

    }

    /** The wait of a player for the next scan. */
    public interface Delay {

        void nin$choose(long now, int delay);

    }

    /** The ores mined in a tick, up to thousands. */
    public static class Mined implements IMessage {

        private final List<BlockPos> ores = new ArrayList<>();

        public Mined() {
        }

        public Mined(List<BlockPos> ores) {
            this.ores.addAll(ores);
        }

        @Override
        public void toBytes(ByteBuf buf) {
            for (BlockPos ore : ores) buf.writeLong(ore.toLong());
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            while (buf.isReadable()) ores.add(BlockPos.fromLong(buf.readLong()));
        }

        public static class Handler implements IMessageHandler<Mined, IMessage> {

            @Override
            public IMessage onMessage(Mined message, MessageContext context) {
                Minecraft.getMinecraft().addScheduledTask(() -> OreVisualScanClientCache.removeAll(message.ores));
                return null;
            }

        }

    }

    /** The sections that changed since the last scan, or all of them. */
    public static class Message implements IMessage {

        public BlockPos center;
        public boolean whole;
        public final List<Section> changed = new ArrayList<>();

        public Message() {
        }

        public Message(BlockPos center, OreVisualScan scan, OreVisualScan last) {
            this.center = center;
            whole = last == null;
            for (Section section : scan.sections()) {
                Section before = whole ? null : last.section(section.key());
                if (before == null || !Arrays.equals(before.ores, section.ores)) changed.add(section);
            }
            if (!whole) for (Section before : last.sections()) if (scan.section(before.key()) == null) changed.add(new Section(before.x, before.y, before.z, NONE));
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeLong(center.toLong()).writeBoolean(whole);
            Map<String, Integer> kinds = new LinkedHashMap<>();
            List<OreEntry> firsts = new ArrayList<>();
            for (Section section : changed) for (OreEntry ore : section.ores) if (kinds.putIfAbsent(kind(ore), kinds.size()) == null) firsts.add(ore);
            buf.writeInt(firsts.size());
            for (OreEntry ore : firsts) {
                ByteBufUtils.writeUTF8String(buf, ore.getOreName());
                ByteBufUtils.writeUTF8String(buf, ore.getDisplayName());
                buf.writeInt(ore.getColor());
            }
            buf.writeInt(changed.size());
            for (Section section : changed) {
                buf.writeInt(section.x).writeShort(section.y).writeInt(section.z).writeShort(section.ores.length);
                for (OreEntry ore : section.ores) {
                    buf.writeShort(Section.index(ore.getPos()));
                    ByteBufUtils.writeVarInt(buf, kinds.get(kind(ore)), 5);
                }
            }
        }

        private static String kind(OreEntry ore) {
            return ore.getOreName() + '\n' + ore.getDisplayName();
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            center = BlockPos.fromLong(buf.readLong());
            whole = buf.readBoolean();
            OreEntry[] kinds = new OreEntry[buf.readInt()];
            for (int i = 0; i < kinds.length; i++) kinds[i] = new OreEntry(BlockPos.ORIGIN, ByteBufUtils.readUTF8String(buf), ByteBufUtils.readUTF8String(buf), buf.readInt());
            for (int left = buf.readInt(); left > 0; left--) {
                Section section = new Section(buf.readInt(), buf.readShort(), buf.readInt(), new OreEntry[buf.readShort()]);
                for (int i = 0; i < section.ores.length; i++) {
                    int index = buf.readShort();
                    OreEntry kind = kinds[ByteBufUtils.readVarInt(buf, 5)];
                    section.ores[i] = new OreEntry(new BlockPos((section.x << 4) + (index >> 8), (section.y << 4) + (index >> 4 & 15), (section.z << 4) + (index & 15)), kind.getOreName(), kind.getDisplayName(), kind.getColor());
                }
                changed.add(section);
            }
        }

        public static class Handler implements IMessageHandler<Message, IMessage> {

            @Override
            public IMessage onMessage(Message message, MessageContext context) {
                Minecraft.getMinecraft().addScheduledTask(() -> OreVisualOverlay.receive(message));
                return null;
            }

        }

    }

}
