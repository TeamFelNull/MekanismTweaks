package dev.felnull.mekanismtweaks.misc;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.MinecraftUtil;
import io.netty.buffer.ByteBuf;
import mekanism.api.MekanismConfig.general;
import mekanism.api.energy.IEnergizedItem;
import mekanism.common.item.ItemAtomicDisassembler;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;

/** A held mining tick has one tick's mining (MiningTool) and goes through the normal player block-break path. */
public final class AtomicDisassemblerContinuousMining {

    private static final Map<EntityPlayerMP, Burst> bursts = new WeakHashMap<>();
    private static final Map<EntityPlayerMP, List<Message>> pending = new HashMap<>();

    private static final class Burst {
        long tick = Long.MIN_VALUE;
        int mined;
        int traced;
        double spent;
        boolean working;

        private Vec3 eye;
        private World eyeWorld;
        private final MiningPower.BurstCharge charge = new MiningPower.BurstCharge();
        void reset(long time) {
            if (tick == time) return;
            charge.finish();
            tick = time;
            mined = 0;
            traced = 0;
            spent = 0;
        }
    }

    public static boolean measureHarvest(EntityPlayerMP player, BooleanSupplier original) {
        Burst burst = bursts.get(player);
        ItemStack stack = player.getHeldItem();
        int limit = limit(stack);
        if (burst == null || burst.tick != player.worldObj.getTotalWorldTime() || limit <= 1 || player.capabilities.isCreativeMode)
            return original.getAsBoolean();
        IEnergizedItem tool = (IEnergizedItem) stack.getItem();
        return burst.charge.measure(stack, limit, () -> tool.getEnergy(stack), stored -> tool.setEnergy(stack, stored), original);
    }

    public static void startedMining(EntityPlayerMP player) {
        ItemStack stack = player.getHeldItem();
        int limit = limit(stack);
        if (limit <= 1) return;
        Burst burst = bursts.computeIfAbsent(player, key -> new Burst());
        if (!burst.working) {
            burst.reset(player.worldObj.getTotalWorldTime());
            burst.mined = limit;
        }
    }

    public static int limit(ItemStack stack) {
        return stack != null && stack.getItem() instanceof MiningTool ? ((MiningTool) stack.getItem()).nin$miningLimit(stack) : 1;
    }

    public static boolean canStart(EntityPlayer player, MovingObjectPosition hit) {
        if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK || player.capabilities.isCreativeMode) return false;
        ItemStack stack = player.getHeldItem();
        if (limit(stack) <= 1) return false;
        World world = player.worldObj;
        int x = hit.blockX, y = hit.blockY, z = hit.blockZ;
        if (!world.blockExists(x, y, z) || world.isAirBlock(x, y, z)) return false;
        Block block = world.getBlock(x, y, z);
        return work(player, stack, block, x, y, z) <= 1 && canPay(player, stack, block, x, y, z);
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        bursts.forEach((player, burst) -> burst.reset(player.worldObj.getTotalWorldTime()));
        Map<EntityPlayerMP, List<Message>> requests;
        synchronized (pending) {
            if (pending.isEmpty()) return;
            requests = new HashMap<>(pending);
            pending.clear();
        }
        requests.forEach((player, samples) -> samples.forEach(sample -> mine(player, sample)));
    }

    private static void mine(EntityPlayerMP player, Message aim) {
        ItemStack stack = player.getHeldItem();
        if (!MekanismTweaks.enableMiscFeatures || player.capabilities.isCreativeMode) return;
        int limit = limit(stack);
        if (limit <= 1 || !aim.valid()) return;
        World world = player.worldObj;
        if (!player.isEntityAlive() || !world.playerEntities.contains(player)) return;
        Burst burst = bursts.computeIfAbsent(player, key -> new Burst());
        burst.reset(world.getTotalWorldTime());

        double reach = Math.max(0, (float) player.theItemInWorldManager.getBlockReachDistance() - 0.5F);
        if (reach <= 0 || burst.mined >= limit) return;
        float previousYaw = player.rotationYaw, previousPitch = player.rotationPitch;
        float yaw = previousYaw, pitch = previousPitch;
        float turn = MiningAim.turn(aim.fromYaw, aim.toYaw), tilt = aim.toPitch - aim.fromPitch;
        Vec3 currentEye = Vec3.createVectorHelper(player.posX, player.posY + player.getEyeHeight(), player.posZ);
        Vec3 previousEye = burst.eyeWorld == world && burst.eye.squareDistanceTo(currentEye) <= reach * reach ? burst.eye : currentEye;
        burst.eyeWorld = world;
        burst.eye = currentEye;
        Vec3 movement = previousEye.subtract(currentEye);
        double distance = movement.lengthVector();
        boolean swept = turn != 0 || tilt != 0 || distance != 0;
        int samples = MiningAim.samples(turn, tilt, distance, aim.requested, limit, burst.traced);
        burst.working = true;
        try {
            for (int i = 0; i < samples && burst.mined < limit && player.worldObj == world && player.getHeldItem() == stack; i++) {
                burst.traced++;
                float fraction = (i + 1F) / samples;
                yaw = MathHelper.wrapAngleTo180_float(aim.fromYaw + turn * fraction);
                pitch = aim.fromPitch + tilt * fraction;
                player.rotationYaw = yaw;
                player.rotationPitch = pitch;
                Vec3 eye = previousEye.addVector(movement.xCoord * fraction, movement.yCoord * fraction, movement.zCoord * fraction);
                boolean mined = mineSample(player, world, stack, burst, reach, eye, currentEye);
                if (!mined && !swept || player.rotationYaw != yaw || player.rotationPitch != pitch) break;
            }
        } finally {
            if (player.rotationYaw == yaw && player.rotationPitch == pitch) {
                player.rotationYaw = previousYaw;
                player.rotationPitch = previousPitch;
            }
            burst.working = false;
        }
    }

    private static boolean mineSample(EntityPlayerMP player, World world, ItemStack stack, Burst burst, double reach, Vec3 eye, Vec3 currentEye) {
        Vec3 look = MinecraftUtil.lookVector(player);
        Vec3 end = eye.addVector(look.xCoord * reach, look.yCoord * reach, look.zCoord * reach);
        MovingObjectPosition hit = world.func_147447_a(eye, end, false, false, true);
        if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK || currentEye.squareDistanceTo(hit.hitVec) > reach * reach) return false;
        int x = hit.blockX, y = hit.blockY, z = hit.blockZ;
        if (!world.blockExists(x, y, z) || MinecraftServer.getServer().isBlockProtected(world, x, y, z, player)) return false;
        Block block = world.getBlock(x, y, z);
        if (block.isAir(world, x, y, z)) return false;
        double work = work(player, stack, block, x, y, z);
        if (work > 1 - burst.spent || !canPay(player, stack, block, x, y, z)) return false;
        int meta = world.getBlockMetadata(x, y, z);
        player.theItemInWorldManager.onBlockClicked(x, y, z, hit.sideHit);
        if (world.getBlock(x, y, z) == block && world.getBlockMetadata(x, y, z) == meta) return false;
        BlockBreakEffects.show(player, x, y, z, block, meta);
        burst.mined++;
        burst.spent += work;
        return true;
    }

    private static double work(EntityPlayer player, ItemStack stack, Block block, int x, int y, int z) {
        return ((MiningTool) stack.getItem()).nin$miningWork(player, stack, block, x, y, z);
    }

    private static boolean canPay(EntityPlayer player, ItemStack stack, Block block, int x, int y, int z) {
        return ((IEnergizedItem) stack.getItem()).getEnergy(stack) >= ((MiningTool) stack.getItem()).nin$breakEnergy(player, stack, block, x, y, z);
    }

    /** The Atomic Disassembler's energy for a block per efficiency. */
    public static double energyPerEfficiency(ItemAtomicDisassembler tool) {
        return general.DISASSEMBLER_USAGE;
    }

    public static class Message implements IMessage, IMessageHandler<Message, IMessage> {

        private float fromYaw, fromPitch, toYaw, toPitch;
        private int requested;

        public Message() {
        }

        public Message(float fromYaw, float fromPitch, float toYaw, float toPitch, int requested) {
            this.fromYaw = fromYaw;
            this.fromPitch = fromPitch;
            this.toYaw = toYaw;
            this.toPitch = toPitch;
            this.requested = requested;
        }

        private boolean valid() {
            return requested > 0 && Math.abs(fromYaw) <= 180 && Math.abs(toYaw) <= 180 && Math.abs(fromPitch) <= 90 && Math.abs(toPitch) <= 90;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            if (buf.readableBytes() < 18) return;
            fromYaw = buf.readFloat();
            fromPitch = buf.readFloat();
            toYaw = buf.readFloat();
            toPitch = buf.readFloat();
            requested = buf.readUnsignedShort();
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeFloat(fromYaw);
            buf.writeFloat(fromPitch);
            buf.writeFloat(toYaw);
            buf.writeFloat(toPitch);
            buf.writeShort(requested);
        }

        @Override
        public IMessage onMessage(Message message, MessageContext context) {
            if (!message.valid()) return null;
            synchronized (pending) {
                List<Message> samples = pending.computeIfAbsent(context.getServerHandler().playerEntity, player -> new ArrayList<>());
                // Keep the latest frame samples if the server is held up for more than a tick.
                if (samples.size() == 64) samples.remove(0);
                samples.add(message);
            }
            return null;
        }

    }

}
