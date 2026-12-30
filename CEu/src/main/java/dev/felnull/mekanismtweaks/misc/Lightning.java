package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import mekanism.common.config.MekanismConfig;
import mekanism.common.lib.effect.BoltEffect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexBuffer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.management.PlayerChunkMap;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The lightning of all a tool or a module does at once, sent together and seen through walls. */
public final class Lightning {

    public static final int ELECTRICITY = 0xCC8AE8FF;
    private static final int BOLTS_PER_MESSAGE = 256;

    private final List<Bolt> bolts = new ArrayList<>();

    /** For what the helmet does, paid for by the distance from the player: from the top of the head, as from the eyes it would be seen only end on. */
    public void addFrom(EntityPlayer player, Vec3d end, int color) {
        bolts.add(new Bolt(player.getPositionVector().add(0, player.height, 0), end, color));
    }

    /** From block to block, or a spark on the same. */
    public void link(BlockPos from, BlockPos to, int color) {
        Vec3d end = center(to);
        bolts.add(new Bolt(center(from), from.equals(to) ? end.add(0, 0.65, 0) : end, color));
    }

    public static Vec3d center(BlockPos pos) {
        return new Vec3d(pos).add(0.5, 0.5, 0.5);
    }

    /** To those who see where the player is, the player too. */
    public void send(EntityPlayerMP player) {
        PlayerChunkMap chunks = player.getServerWorld().getPlayerChunkMap();
        for (int first = 0; first < bolts.size(); first += BOLTS_PER_MESSAGE) {
            Message message = new Message(bolts.subList(first, Math.min(bolts.size(), first + BOLTS_PER_MESSAGE)));
            for (EntityPlayer viewer : player.world.playerEntities)
                if (chunks.isPlayerWatchingChunk((EntityPlayerMP) viewer, player.chunkCoordX, player.chunkCoordZ)) MekanismTweaks.network.sendTo(message, (EntityPlayerMP) viewer);
        }
    }

    private static final class Bolt {

        private final Vec3d start, end;
        private final int color;

        private Bolt(Vec3d start, Vec3d end, int color) {
            this.start = start;
            this.end = end;
            this.color = color;
        }

    }

    public static class Message implements IMessage {

        private List<Bolt> bolts = new ArrayList<>();

        public Message() {
        }

        private Message(List<Bolt> bolts) {
            this.bolts = bolts;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            for (Bolt bolt : bolts) {
                buf.writeDouble(bolt.start.x).writeDouble(bolt.start.y).writeDouble(bolt.start.z);
                buf.writeFloat((float) (bolt.end.x - bolt.start.x)).writeFloat((float) (bolt.end.y - bolt.start.y)).writeFloat((float) (bolt.end.z - bolt.start.z));
                buf.writeInt(bolt.color);
            }
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            while (buf.isReadable()) {
                Vec3d start = new Vec3d(buf.readDouble(), buf.readDouble(), buf.readDouble());
                bolts.add(new Bolt(start, start.add(buf.readFloat(), buf.readFloat(), buf.readFloat()), buf.readInt()));
            }
        }

        public static class Handler implements IMessageHandler<Message, IMessage> {

            @Override
            public IMessage onMessage(Message message, MessageContext context) {
                Minecraft.getMinecraft().addScheduledTask(() -> Renderer.show(message.bolts));
                return null;
            }

        }

    }

    /** Looks as with Mekanism's BoltRenderer, which works out and sends the corners of all bolts again each frame, seconds of them where Automatic Ore Mining strikes thousands. */
    @Mod.EventBusSubscriber(modid = "mekanismtweaks", value = Side.CLIENT)
    public static final class Renderer {

        private static final int LIFESPAN = 12;

        private static final BufferBuilder corners = new BufferBuilder(1 << 16);
        private static final List<Batch> batches = new ArrayList<>();

        private static void show(List<Bolt> bolts) {
            if (!MekanismConfig.current().client.renderToolAOEParticles.val() || Minecraft.getMinecraft().world == null) return;
            long started = VeinProfile.ENABLED ? System.nanoTime() : 0;
            List<List<BoltEffect.BoltQuads>> shapes = new ArrayList<>();
            int[] colors = new int[bolts.size()];
            for (Bolt bolt : bolts) {
                colors[shapes.size()] = bolt.color;
                shapes.add(new BoltEffect(BoltEffect.BoltRenderInfo.electricity(), bolt.start, bolt.end, 10).size(0.015F).generate());
            }
            batches.add(new Batch(shapes, colors, time(Minecraft.getMinecraft().getRenderPartialTicks())));
            if (started != 0) VeinProfile.lightning(bolts.size(), System.nanoTime() - started);
        }

        @SubscribeEvent
        public static void render(RenderWorldLastEvent event) {
            double time = time(event.getPartialTicks());
            batches.removeIf(batch -> batch.isOver(time));
            if (batches.isEmpty()) return;
            RenderManager camera = Minecraft.getMinecraft().getRenderManager();
            GlStateManager.disableDepth();
            GlStateManager.depthMask(false);
            GlStateManager.disableTexture2D();
            GlStateManager.disableLighting();
            GlStateManager.disableCull();
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE);
            GlStateManager.glEnableClientState(GL11.GL_VERTEX_ARRAY);
            GlStateManager.glEnableClientState(GL11.GL_COLOR_ARRAY);
            for (Batch batch : batches) batch.draw(time, camera.viewerPosX, camera.viewerPosY, camera.viewerPosZ);
            OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, 0);
            GlStateManager.glDisableClientState(GL11.GL_VERTEX_ARRAY);
            GlStateManager.glDisableClientState(GL11.GL_COLOR_ARRAY);
            GlStateManager.resetColor();
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            GlStateManager.disableBlend();
            GlStateManager.enableCull();
            GlStateManager.enableTexture2D();
            GlStateManager.depthMask(true);
            GlStateManager.enableDepth();
        }

        private static double time(float partialTicks) {
            return Minecraft.getMinecraft().world.getTotalWorldTime() + (double) partialTicks;
        }

        /** Bolts that strike at once, kept on the GPU. */
        private static final class Batch {

            private static final int FACE = 4, STRIDE = 16;

            private final double struck;
            private final Vec3d origin;
            private final float[] places; // How far along its bolt each piece ends, in order, for those shown at a time to be next to each other.
            private final VertexBuffer buffer = new VertexBuffer(DefaultVertexFormats.POSITION_COLOR);

            private Batch(List<List<BoltEffect.BoltQuads>> bolts, int[] colors, double struck) {
                this.struck = struck;
                origin = bolts.get(0).get(0).getVecs().get(0);
                List<BoltEffect.BoltQuads> pieces = new ArrayList<>();
                IntArrayList pieceColors = new IntArrayList();
                for (int bolt = 0; bolt < colors.length; bolt++)
                    for (BoltEffect.BoltQuads piece : bolts.get(bolt)) {
                        pieces.add(piece);
                        pieceColors.add(colors[bolt]);
                    }
                long[] order = new long[pieces.size()];
                int next = 0;
                for (List<BoltEffect.BoltQuads> bolt : bolts)
                    for (int i = 1; i <= bolt.size(); i++) order[next] = (long) Float.floatToIntBits(i / (float) bolt.size()) << 32 | next++;
                Arrays.sort(order);

                places = new float[order.length];
                corners.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
                for (int i = 0; i < order.length; i++) {
                    places[i] = Float.intBitsToFloat((int) (order[i] >> 32));
                    int color = pieceColors.getInt((int) order[i]);
                    List<Vec3d> faces = pieces.get((int) order[i]).getVecs();
                    addFace(faces.subList(0, FACE), color);
                    addFace(faces.subList(2 * FACE, 3 * FACE), color);
                }
                corners.finishDrawing();
                corners.reset();
                buffer.bufferData(corners.getByteBuffer());
            }

            /** Each comes from both sides, which both show, so once with the light of the two. */
            private void addFace(List<Vec3d> face, int color) {
                for (Vec3d corner : face)
                    corners.pos(corner.x - origin.x, corner.y - origin.y, corner.z - origin.z).color(light(color >> 16, color), light(color >> 8, color), light(color, color), 255).endVertex();
            }

            private static int light(int channel, int color) {
                return Math.min(255, 2 * Math.round((channel & 0xFF) * (color >>> 24) / 255F));
            }

            private boolean isOver(double time) {
                if (time >= struck && time < struck + LIFESPAN) return false;
                buffer.deleteGlBuffers();
                return true;
            }

            /** Grows from its start for the first half and goes from there for the second. */
            private void draw(double time, double x, double y, double z) {
                float halves = (float) (time - struck) / LIFESPAN * 2;
                int first = until(halves - 1), last = until(halves);
                if (first == last) return;
                GlStateManager.pushMatrix();
                GlStateManager.translate(origin.x - x, origin.y - y, origin.z - z);
                buffer.bindBuffer();
                GlStateManager.glVertexPointer(3, GL11.GL_FLOAT, STRIDE, 0);
                GlStateManager.glColorPointer(4, GL11.GL_UNSIGNED_BYTE, STRIDE, 12);
                GlStateManager.glDrawArrays(GL11.GL_QUADS, first * 2 * FACE, (last - first) * 2 * FACE);
                GlStateManager.popMatrix();
            }

            private int until(float place) {
                int low = 0, high = places.length;
                while (low < high) {
                    int middle = low + high >>> 1;
                    if (places[middle] <= place) low = middle + 1;
                    else high = middle;
                }
                return low;
            }

        }

    }

}
