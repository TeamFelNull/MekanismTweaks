package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import mekanism.api.Coord4D;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.play.server.SPacketParticles;
import net.minecraft.network.play.server.SPacketSoundEffect;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.BiConsumer;
import java.util.function.LongPredicate;

/** The effects of a single player harvest, using only the blocks it actually removed. */
public final class MiningEffects {

    private static final ThreadLocal<MiningEffects> active = new ThreadLocal<>();
    private static final ThreadLocal<EntityPlayerMP> unpredicted = new ThreadLocal<>();

    private final AtomicDisassemblerParticles particles = new AtomicDisassemblerParticles();
    private final Long2LongOpenHashMap parents = new Long2LongOpenHashMap();
    private final LongArrayList broken = new LongArrayList();
    private final EntityPlayerMP player;
    private final BlockPos origin;
    private List<EntityPlayerMP> individualViewers;
    private BlastingLinks blastingLinks;

    private MiningEffects(EntityPlayerMP player, BlockPos origin) {
        this.player = player;
        this.origin = origin;
    }

    public static boolean harvest(EntityPlayerMP player, World world, BlockPos origin, BooleanSupplier original) {
        if (active.get() != null) return original.getAsBoolean();
        long started = VeinProfile.ENABLED ? System.nanoTime() : 0;
        IBlockState initial = world.getBlockState(origin);
        MiningEffects effects = new MiningEffects(player, origin);
        boolean mined = false;
        active.set(effects);
        try {
            mined = original.getAsBoolean();
            return mined;
        } finally {
            active.remove();
            if (!effects.broken.isEmpty()) {
                long harvested = started == 0 ? 0 : System.nanoTime();
                if (mined) effects.particles.add(initial.getBlock(), initial.getBlock().getMetaFromState(initial));
                effects.send(player, world, origin, initial, mined);
                if (started != 0) VeinProfile.miningBatch(origin, effects.broken.size() + (mined ? 1 : 0), harvested - started, System.nanoTime() - harvested);
            } else if (mined) {
                BlockBreakEffects.broadcast(world, null, origin, initial);
            }
        }
    }

    public static boolean hasExtraBlocks() {
        MiningEffects batch = active.get();
        return batch != null && !batch.broken.isEmpty();
    }

    public static boolean extraBlock(EntityPlayerMP player, BlockPos pos) {
        MiningEffects batch = active.get();
        return batch != null && batch.player == player && !batch.origin.equals(pos) || unpredicted.get() == player;
    }

    /** Mines what the player's client does not break itself, which the usual chunk updates are enough to tell. */
    public static void unpredicted(EntityPlayerMP player, Runnable mine) {
        unpredicted.set(player);
        try {
            mine.run();
        } finally {
            unpredicted.remove();
        }
    }

    public static boolean mining(EntityPlayer player, BlockPos pos) {
        MiningEffects batch = active.get();
        return batch != null && batch.player == player && batch.origin.equals(pos);
    }

    public static void broken(BlockPos pos, IBlockState state) {
        MiningEffects batch = active.get();
        if (batch == null) return;
        batch.broken.add(pos.toLong());
        batch.particles.add(state.getBlock(), state.getBlock().getMetaFromState(state));
        if (batch.individualViewers == null) {
            batch.individualViewers = new ArrayList<>();
            for (EntityPlayer viewer : batch.player.world.playerEntities)
                if (viewer instanceof EntityPlayerMP && !GabaAna.of(viewer).gather) batch.individualViewers.add((EntityPlayerMP) viewer);
        }
        for (EntityPlayerMP viewer : batch.individualViewers)
            if (viewer.getDistanceSq(pos) < 64 * 64) showBlock(viewer, pos, state);
    }

    private static void showBlock(EntityPlayerMP viewer, BlockPos pos, IBlockState state) {
        BlockBreakEffects.show(viewer, pos, state);
    }

    public static void link(Coord4D from, Coord4D to) {
        link(from.getPos(), to.getPos());
    }

    public static boolean link(BlockPos from, BlockPos to) {
        MiningEffects batch = active.get();
        if (batch == null) return false;
        batch.parents.put(to.toLong(), from.toLong());
        return true;
    }

    public static void linkBlastingAfterHarvest(BlastingLinks links) {
        MiningEffects batch = active.get();
        if (batch != null) batch.blastingLinks = links;
    }

    public interface BlastingLinks {

        void record(LongPredicate mined, BiConsumer<Coord4D, Coord4D> link);

    }

    public interface ClickFace {

        EnumFacing nin$clickedFace(BlockPos pos);

    }

    private void send(EntityPlayerMP player, World world, BlockPos pos, IBlockState originState, boolean originMined) {
        float x = pos.getX() + 0.5F, y = pos.getY() + 0.5F, z = pos.getZ() + 0.5F;
        SoundType sound = originMined ? originState.getBlock().getSoundType(originState, world, pos, player) : null;
        Int2ObjectOpenHashMap<Particles> bursts = new Int2ObjectOpenHashMap<>();
        for (EntityPlayer viewer : world.playerEntities) {
            if (!(viewer instanceof EntityPlayerMP) || viewer.getDistanceSq(x, y, z) > 64 * 64) continue;
            EntityPlayerMP recipient = (EntityPlayerMP) viewer;
            GabaAna settings = GabaAna.of(viewer);
            if (!settings.gather) {
                if (originMined) showBlock(recipient, pos, originState);
                continue;
            }
            if (sound != null) recipient.connection.sendPacket(new SPacketSoundEffect(sound.getBreakSound(), SoundCategory.BLOCKS, x, y, z,
                    (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8F));
            int limit = settings.particleLimit;
            if (limit == 0) continue;
            Particles burst = bursts.computeIfAbsent(limit, budget -> new Particles(x, y, z, particles, budget));
            if (burst.shares.length != 0) MekanismTweaks.network.sendTo(burst, recipient);
        }

        LongOpenHashSet mined = new LongOpenHashSet(broken);
        long anchor = originMined ? pos.toLong() : broken.getLong(0);
        mined.add(anchor);
        if (blastingLinks != null) blastingLinks.record(mined::contains, (from, to) -> parents.put(to.getPos().toLong(), from.getPos().toLong()));
        Lightning lightning = new Lightning();
        boolean markOrigin = originMined && parents.containsKey(anchor) && parents.get(anchor) == anchor;
        for (int i = markOrigin ? -1 : 0; i < broken.size(); i++) {
            long target = i < 0 ? anchor : broken.getLong(i);
            long parent = parents.getOrDefault(target, anchor);
            if (!mined.contains(parent)) parent = anchor;
            if (parent != target || parents.containsKey(target)) lightning.link(BlockPos.fromLong(parent), BlockPos.fromLong(target), Lightning.ELECTRICITY);
        }
        lightning.send(player);
    }

    public static class Particles implements IMessage {

        private float x, y, z;
        private int[] shares;

        public Particles() {
        }

        private Particles(float x, float y, float z, AtomicDisassemblerParticles particles, int limit) {
            this.x = x;
            this.y = y;
            this.z = z;
            IntArrayList entries = new IntArrayList();
            particles.send(limit, (state, count) -> {
                entries.add(state);
                entries.add(count);
            });
            shares = entries.toIntArray();
        }

        @Override public void toBytes(ByteBuf buf) {
            buf.writeFloat(x).writeFloat(y).writeFloat(z).writeShort(shares.length / 2);
            for (int i = 0; i < shares.length; i += 2) buf.writeInt(shares[i]).writeShort(shares[i + 1]);
        }

        @Override public void fromBytes(ByteBuf buf) {
            x = buf.readFloat();
            y = buf.readFloat();
            z = buf.readFloat();
            int kinds = buf.readUnsignedShort();
            if (kinds > AtomicDisassemblerParticles.MAX_LIMIT || buf.readableBytes() < 6 * kinds) {
                shares = new int[0];
                return;
            }
            shares = new int[2 * kinds];
            int remaining = AtomicDisassemblerParticles.MAX_LIMIT;
            for (int i = 0; i < shares.length; i += 2) {
                shares[i] = buf.readInt();
                shares[i + 1] = Math.min(remaining, buf.readUnsignedShort());
                remaining -= shares[i + 1];
            }
        }

        public static class Handler implements IMessageHandler<Particles, IMessage> {

            @Override public IMessage onMessage(Particles message, MessageContext context) {
                Minecraft mc = Minecraft.getMinecraft();
                mc.addScheduledTask(() -> {
                    Entity view = mc.getRenderViewEntity();
                    if (view == null || mc.getConnection() == null || mc.gameSettings.particleSetting >= 2
                            || view.getDistanceSq(message.x, message.y, message.z) > 36 * 36) return;
                    long started = VeinProfile.ENABLED ? System.nanoTime() : 0;
                    int count = 0;
                    for (int i = 0; i < message.shares.length; i += 2) {
                        int particles = message.shares[i + 1];
                        if (particles == 0) break;
                        mc.getConnection().handleParticles(new SPacketParticles(EnumParticleTypes.BLOCK_CRACK, false, message.x, message.y,
                                message.z, 0.3F, 0.3F, 0.3F, 0.15F, particles, message.shares[i]));
                        count += particles;
                    }
                    if (started != 0 && count > 0) VeinProfile.particles(count, System.nanoTime() - started);
                });
                return null;
            }

        }

    }

}
