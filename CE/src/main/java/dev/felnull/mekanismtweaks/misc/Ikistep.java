package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.MinecraftUtil;
import dev.felnull.mekanismtweaks.ModPresence;
import dev.felnull.mekanismtweaks.DiagnosticLog;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import io.netty.buffer.ByteBuf;
import mekanism.api.energy.IEnergizedItem;
import mekanism.common.Mekanism;
import mekanism.common.item.ItemFreeRunners;
import mekanism.mekasuit.common.config.MekaSuitConfig;
import mekanism.mekasuit.common.content.gear.MekaSuitMobilityHelper;
import mekanism.mekasuit.common.item.ItemMekaSuitArmor;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.particle.ParticleDigging;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.CPacketPlayer;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.Map;
import java.util.List;
import java.util.WeakHashMap;

/** Ikistep, after IkisugiStepUp: Free Runners step up IkistepScale times as high as by themselves, using energy for the height above that. */
public class Ikistep {

    private static final Map<EntityPlayer, Step> steps = new WeakHashMap<>();
    private static final Map<EntityPlayer, Kick> kicks = new WeakHashMap<>();

    /** The Free Runners being worn and on, or null. */
    public static ItemStack freeRunners(EntityPlayer player) {
        if (!MekanismTweaks.enableIkistep) return null;
        ItemStack boots = player.getItemStackFromSlot(EntityEquipmentSlot.FEET);
        if (boots.getItem() instanceof ItemFreeRunners) return Mekanism.freeRunnerOn.contains(player.getUniqueID()) ? boots : null;
        return mekaStep(boots) > 0 ? boots : null;
    }

    /** The height Free Runners step up by themselves: 1.002 blocks and as much higher as Jump Boost jumps, besides what other mods add to the step height. */
    public static float baseStep(EntityPlayer player, float stepHeight) {
        float assist = mekaStep(player.getItemStackFromSlot(EntityEquipmentSlot.FEET));
        return (assist > 0 ? stepHeight + assist : stepHeight + 1.002F - MinecraftUtil.PLAYER_STEP_HEIGHT) + MinecraftUtil.jumpBoostHeightBonus(player);
    }

    private static float mekaStep(ItemStack boots) {
        return boots != null && ModPresence.exists("mekanismmekasuit") && boots.getItem() instanceof ItemMekaSuitArmor
                ? MekaSuitMobilityHelper.getStepHeight(boots) : 0;
    }

    /** IkistepScale times the base, as high as the energy left after the fall a step up lands from pays for. */
    public static float step(EntityPlayer player, ItemStack freeRunners, float base, boolean explicit) {
        double ground = player.onGround ? 0 : distanceToGround(player, explicit ? player.posY : base * MekanismTweaks.ikistepAutoHeight);
        double limit = explicit ? base * MekanismTweaks.ikistepScale : base * MekanismTweaks.ikistepAutoHeight - ground;
        if (limit <= 0) return 0;
        float scaled = (float) Math.min(base * MekanismTweaks.ikistepScale, limit);
        double energy = energy(player);
        double fallDamage = MinecraftUtil.fallDamage(player);
        double fallCost = freeRunners.getItem() instanceof ItemFreeRunners ? fallDamage * 50 * fallEnergyFactor(player)
                : Math.ceil(fallDamage * ((ItemMekaSuitArmor) freeRunners.getItem()).getDamageAbsorptionRatio() * MekaSuitConfig.suitDamageUsage);
        double left = storedEnergy(freeRunners) - fallCost - ground * MekanismTweaks.energyUsageMidair;
        if (ground > 0 && left < 0) return 0;
        if (scaled <= base || energy <= 0) return scaled;
        return (float) Math.min(scaled, base * (1 + Math.sqrt(Math.max(0, left) / energy)));
    }

    /** Tells the server the client's player lands where it is, at the bottom of box, kicking off the air before a step up moves it. */
    @SideOnly(Side.CLIENT)
    public static void kickOff(EntityPlayer player, AxisAlignedBB box) {
        ((EntityPlayerSP) player).connection.sendPacket(new CPacketPlayer.Position(player.posX, box.minY, player.posZ, true));
    }

    /** Whether the player wears Free Runners and pays the energy of a step up as high as its client took, above the base, unless Unbreaking saves it as for falls. */
    public static boolean payForStep(EntityPlayer player, float rise, boolean explicit, boolean execute) {
        ItemStack freeRunners = freeRunners(player);
        if (freeRunners == null) return false;
        double base = baseStep(player, player.stepHeight);
        double ground = player.onGround ? 0 : distanceToGround(player, explicit ? player.posY : base * MekanismTweaks.ikistepAutoHeight);
        if (rise > base * MekanismTweaks.ikistepScale || !explicit && rise + ground > base * MekanismTweaks.ikistepAutoHeight) return false;
        double cost = stepCost(energy(player), rise, base) + ground * MekanismTweaks.energyUsageMidair;
        double stored = storedEnergy(freeRunners);
        if (cost > stored) return false;
        if (execute && !EnchantmentEffect.negateDamage(freeRunners)) setEnergy(freeRunners, stored - cost);
        return true;
    }

    /** The server takes the step up the client reported for the player's next move: the rise, paid for, or -1 if it could not be; 0 if none. */
    public static Step takeStep(EntityPlayer player) {
        Step step = steps.remove(player);
        kicks.remove(player);
        if (!MekanismTweaks.enableIkistep || step == null) return null;
        if (!payForStep(player, step.rise, step.explicit, false)) return new Step(-1, step.explicit, step.midair);
        kicks.put(player, new Kick(player.posX, player.posY, player.posZ, step.midair));
        return step;
    }

    public static boolean isAirStep(EntityPlayer player) {
        Kick kick = kicks.get(player);
        return kick != null && kick.midair;
    }

    public static final class Step {

        public final float rise;
        public final boolean explicit;
        public final boolean midair;

        private Step(float rise, boolean explicit, boolean midair) {
            this.rise = rise;
            this.explicit = explicit;
            this.midair = midair;
        }

    }

    /** Shows a paid step's kick at its starting position, using the landing particles for its height. */
    public static void kickStep(EntityPlayerMP player, float rise) {
        Kick kick = kicks.remove(player);
        if (kick == null || rise <= baseStep(player, player.stepHeight) + 0.001F) return;
        boolean midair = kick.midair;
        WorldServer world = player.getServerWorld();
        double fallDistance = Math.max(0, player.fallDistance - 3);
        double groundDistance = midair ? distanceToGround(player) : 0;
        if (midair) sendAirKick(player, kick.x, kick.y, kick.z, fallDistance + groundDistance);
        BlockPos pos = new BlockPos(kick.x, kick.y - 0.2, kick.z);
        IBlockState state = world.getBlockState(pos);
        if (state.getBlock().isAir(state, world, pos)) {
            if (!midair) return;
            state = Blocks.STAINED_GLASS.getDefaultState();
        }
        int count = kickParticleCount(fallDistance + rise);
        if (!state.getBlock().addLandingEffects(state, world, pos, state, player, count)) {
            world.spawnParticle(EnumParticleTypes.BLOCK_DUST, kick.x, kick.y, kick.z, count, 0, 0, 0, 0.15, Block.getStateId(state));
        }
    }

    public static int kickParticleCount(double distance) {
        return (int) (150 * Math.min(2.5, 0.2 + Math.ceil(10 * Math.max(0, distance)) / 150));
    }

    public static double airKickSpeed(double angle) {
        return Math.max(0.15, 0.30 - 0.15 * angle / (Math.PI / 4));
    }

    private static void sendAirKick(EntityPlayerMP player, double x, double y, double z, double distance) {
        MekanismTweaks.network.sendToAllAround(new AirKickParticles(kickParticleCount(distance), x, y, z),
                new NetworkRegistry.TargetPoint(player.dimension, x, y, z, 64));
    }

    private static final class Kick {

        private final double x, y, z;
        private final boolean midair;

        private Kick(double x, double y, double z, boolean midair) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.midair = midair;
        }

    }

    /** The step cost coefficient, reduced by the same mitigation as fall energy. */
    private static double energy(EntityPlayer player) {
        return MekanismTweaks.energyUsageIkistep * fallEnergyFactor(player);
    }

    public static double stepCost(double energy, double rise, double base) {
        double extra = Math.max(0, rise / base - 1);
        return energy * extra * extra;
    }

    public static double distanceToGround(EntityPlayer player) {
        return distanceToGround(player, player.getEntityBoundingBox().minY);
    }

    public static double distanceToGround(EntityPlayer player, double maxDistance) {
        AxisAlignedBB box = player.getEntityBoundingBox();
        double bottom = Math.max(0, box.minY - maxDistance);
        AxisAlignedBB search = new AxisAlignedBB(box.minX, bottom, box.minZ, box.maxX, box.maxY, box.maxZ);
        List<AxisAlignedBB> collisions = player.world.getCollisionBoxes(player, search);
        double ground = Double.POSITIVE_INFINITY;
        for (AxisAlignedBB collision : collisions) {
            if (collision.maxY <= box.minY) ground = Math.min(ground, box.minY - collision.maxY);
        }
        return Double.isFinite(ground) ? Math.max(0, ground) : Math.min(Math.max(0, box.minY), maxDistance);
    }

    public static double airJumpCost(EntityPlayer player) {
        ItemStack boots = freeRunners(player);
        if (boots == null) return Double.POSITIVE_INFINITY;
        return energy(player) * MinecraftUtil.fallDamage(player)
                + midairJumpCost(distanceToGround(player), MekanismTweaks.energyUsageMidair, MinecraftUtil.PLAYER_STEP_HEIGHT);
    }

    public static double midairJumpCost(double groundDistance, double energy, double normalStepHeight) {
        return energy * Math.max(0, groundDistance) / normalStepHeight;
    }

    public static boolean payForAirJump(EntityPlayer player) {
        ItemStack boots = freeRunners(player);
        if (boots == null) return false;
        double cost = airJumpCost(player), stored = storedEnergy(boots);
        if (cost > stored) return false;
        setEnergy(boots, stored - cost);
        if (player instanceof EntityPlayerMP) ((EntityPlayerMP) player).inventoryContainer.detectAndSendChanges();
        player.fallDistance = 0;
        return true;
    }

    public static boolean canPayForAirJump(EntityPlayer player) {
        ItemStack boots = freeRunners(player);
        return boots != null && airJumpCost(player) <= storedEnergy(boots);
    }

    public static void logAirJump(String side, EntityPlayer player, boolean enabled, boolean airborne, boolean canPay) {
        ItemStack boots = player.getItemStackFromSlot(EntityEquipmentSlot.FEET);
        if (boots == null || !(boots.getItem() instanceof IEnergizedItem || boots.getItem() instanceof Equipment)) boots = null;
        double stored = boots == null ? 0 : storedEnergy(boots);
        double cost = boots == null ? Double.POSITIVE_INFINITY : airJumpCost(player);
        DiagnosticLog.debug("Air jump {} enabled={} midair={} onGround={} boots={} canPay={} fallDistance={} groundDistance={} cost={} stored={}",
                side, enabled, MekanismTweaks.ikistepMidair, player.onGround, boots != null, canPay,
                player.fallDistance, distanceToGround(player), cost, stored);
    }

    private static double storedEnergy(ItemStack boots) {
        return boots.getItem() instanceof Equipment ? ((Equipment) boots.getItem()).nin$energy(boots)
                : ((IEnergizedItem) boots.getItem()).getEnergy(boots);
    }

    private static void setEnergy(ItemStack boots, double energy) {
        if (boots.getItem() instanceof Equipment) ((Equipment) boots.getItem()).nin$energy(boots, energy);
        else ((IEnergizedItem) boots.getItem()).setEnergy(boots, energy);
    }

    public interface Equipment {

        float nin$stepBoost(ItemStack boots);

        double nin$fallEnergyPerDamage();

        double nin$energy(ItemStack boots);

        void nin$energy(ItemStack boots, double energy);

    }

    /** The share of a fall's damage Free Runners use energy for: what mitigation leaves with FreeRunnersMitigatedFallDamage, else all as Mekanism. */
    public static float fallEnergyFactor(EntityLivingBase entity) {
        return MekanismTweaks.freeRunnersMitigatedFallDamage ? MinecraftUtil.fallDamageFactor(entity) : 1;
    }

    /** Tells the server how high the client's player stepped up with Free Runners, for it to use the energy. */
    public static class StepMessage implements IMessage, IMessageHandler<StepMessage, IMessage> {

        private float rise;
        private boolean explicit;
        private boolean midair;

        public StepMessage() {
        }

        public StepMessage(float rise, boolean explicit, boolean midair) {
            this.rise = rise;
            this.explicit = explicit;
            this.midair = midair;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            rise = buf.readFloat();
            explicit = buf.readBoolean();
            midair = buf.readBoolean();
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeFloat(rise);
            buf.writeBoolean(explicit);
            buf.writeBoolean(midair);
        }

        @Override
        public IMessage onMessage(StepMessage message, MessageContext context) {
            EntityPlayerMP player = context.getServerHandler().player;
            if (Float.isFinite(message.rise) && message.rise > 0) player.getServerWorld().addScheduledTask(() -> steps.put(player, new Step(message.rise, message.explicit, message.midair)));
            return null;
        }

    }

    public static class AirJumpMessage implements IMessage, IMessageHandler<AirJumpMessage, IMessage> {

        @Override
        public void fromBytes(ByteBuf buf) {
        }

        @Override
        public void toBytes(ByteBuf buf) {
        }

        @Override
        public IMessage onMessage(AirJumpMessage message, MessageContext context) {
            EntityPlayerMP player = context.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                boolean enabled = MekanismTweaks.enableIkistep;
                boolean airborne = !player.onGround;
                boolean canPay = enabled && airborne && canPayForAirJump(player);
                logAirJump("server", player, enabled, airborne, canPay);
                if (canPay) {
                    double groundDistance = distanceToGround(player);
                    double fallDistance = Math.max(0, player.fallDistance - 3);
                    payForAirJump(player);
                    player.jump();
                    sendAirKick(player, player.posX, player.posY, player.posZ, fallDistance + groundDistance);
                    WorldServer world = player.getServerWorld();
                    IBlockState state = Blocks.STAINED_GLASS.getDefaultState();
                    int count = kickParticleCount(fallDistance + MinecraftUtil.jumpHeight(player.motionY));
                    if (!state.getBlock().addLandingEffects(state, world, player.getPosition(), state, player, count)) {
                        world.spawnParticle(EnumParticleTypes.BLOCK_DUST, player.posX, player.posY, player.posZ, count, 0, 0, 0, 0.15, Block.getStateId(state));
                    }
                    player.velocityChanged = true;
                }
            });
            return null;
        }

    }

    public static class AirKickParticles implements IMessage, IMessageHandler<AirKickParticles, IMessage> {

        private int count;
        private double x, y, z;

        public AirKickParticles() {
        }

        private AirKickParticles(int count, double x, double y, double z) {
            this.count = count;
            this.x = x;
            this.y = y;
            this.z = z;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            count = buf.readInt();
            x = buf.readDouble();
            y = buf.readDouble();
            z = buf.readDouble();
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeInt(count);
            buf.writeDouble(x);
            buf.writeDouble(y);
            buf.writeDouble(z);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public IMessage onMessage(AirKickParticles message, MessageContext context) {
            Minecraft.getMinecraft().addScheduledTask(() -> spawnAirKick(message));
            return null;
        }

        @SideOnly(Side.CLIENT)
        private static void spawnAirKick(AirKickParticles message) {
            Minecraft minecraft = Minecraft.getMinecraft();
            World world = minecraft.world;
            if (world == null) return;
            for (int i = 0; i < message.count; i++) {
                double azimuth = world.rand.nextDouble() * Math.PI * 2;
                double horizontalX = Math.cos(azimuth), horizontalZ = Math.sin(azimuth);
                double maxAngle = Math.atan(1 / Math.max(Math.abs(horizontalX), Math.abs(horizontalZ)));
                double angle = world.rand.nextDouble() * maxAngle;
                double horizontal = Math.sin(angle);
                double directionX = horizontal * horizontalX;
                double directionY = -Math.cos(angle);
                double directionZ = horizontal * horizontalZ;
                double speed = airKickSpeed(angle);
                ParticleDigging particle = new KickParticle(world, message.x, message.y, message.z,
                        directionX * speed, directionY * speed, directionZ * speed);
                minecraft.effectRenderer.addEffect(particle);
            }
        }

    }

    @SideOnly(Side.CLIENT)
    private static final class KickParticle extends ParticleDigging {

        private KickParticle(World world, double x, double y, double z, double motionX, double motionY, double motionZ) {
            super(world, x, y, z, motionX, motionY, motionZ, Blocks.STAINED_GLASS.getDefaultState());
            this.init();
            this.motionX = motionX;
            this.motionY = motionY;
            this.motionZ = motionZ;
        }

    }

}
