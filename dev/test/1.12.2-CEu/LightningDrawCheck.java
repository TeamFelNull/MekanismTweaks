// devtest: with Mixins

import dev.felnull.mekanismtweaks.misc.Lightning;
import mekanism.client.render.lib.effect.BoltRenderer;
import mekanism.common.lib.Color;
import mekanism.common.lib.effect.BoltEffect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.SimpleReloadableResourceManager;
import net.minecraft.client.resources.data.MetadataSerializer;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.Pbuffer;
import org.lwjgl.opengl.PixelFormat;
import org.lwjgl.util.glu.GLU;

import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** The lightning of mining, against Mekanism's BoltRenderer with the same bolts. */
public class LightningDrawCheck extends Gear {

    private static final int WIDTH = 1920, HEIGHT = 1009, LIFESPAN = 12;

    private static final List<BoltRenderer.BoltInstance> bolts = new ArrayList<>();

    private static List<Object> batches;
    private static Constructor<?> batch;
    private static long now;

    private static class Clock extends WorldClient {

        private Clock() {
            super(null, null, 0, null, null);
        }

        @Override
        public long getTotalWorldTime() {
            return now;
        }

    }

    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        System.setProperty("org.lwjgl.librarypath", new File(System.getProperty("natives", "../../../../run/natives/lwjgl2")).getAbsolutePath());
        setUp();
        Pbuffer screen = new Pbuffer(WIDTH, HEIGHT, new PixelFormat(8, 24, 0), null, null);
        screen.makeCurrent();
        OpenGlHelper.initializeTextures();
        Minecraft minecraft = (Minecraft) unsafe.allocateInstance(Minecraft.class);
        set(Minecraft.class, "instance", null, minecraft);
        minecraft.gameSettings = (GameSettings) unsafe.allocateInstance(GameSettings.class);
        set(Minecraft.class, "resourceManager", minecraft, new SimpleReloadableResourceManager(new MetadataSerializer())); // Where the glint listens.
        minecraft.world = (WorldClient) unsafe.allocateInstance(Clock.class);
        RenderManager camera = (RenderManager) unsafe.allocateInstance(RenderManager.class);
        set(Minecraft.class, "renderManager", minecraft, camera);
        camera.viewerPosX = 100.3;
        camera.viewerPosY = 64;
        camera.viewerPosZ = -200.7;
        GlStateManager.viewport(0, 0, WIDTH, HEIGHT);
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.loadIdentity();
        GLU.gluPerspective(70, WIDTH / (float) HEIGHT, 0.05F, 1000);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.loadIdentity();
        GlStateManager.rotate(30, 1, 0, 0);
        GlStateManager.translate(0, -1.62F, 0);

        Field field = Lightning.Renderer.class.getDeclaredField("batches");
        field.setAccessible(true);
        batches = (List<Object>) field.get(null);
        batch = Class.forName("dev.felnull.mekanismtweaks.misc.Lightning$Renderer$Batch").getDeclaredConstructor(List.class, int[].class, double.class);
        batch.setAccessible(true);

        // The same bolts, a few, through their whole time.
        now = 1000;
        strike(new Random(5), 40, 10);
        for (int age = 2; age <= LIFESPAN; age += 2) {
            now = 1000 + age;
            int[] before = frame(false, 0.3F), after = frame(true, 0.3F);
            int drawn = 0, off = 0;
            for (int i = 0; i < before.length; i++) {
                int most = 0;
                for (int shift = 0; shift < 24; shift += 8) most = Math.max(most, Math.abs((before[i] >> shift & 0xFF) - (after[i] >> shift & 0xFF)));
                if (before[i] != before[0] || after[i] != after[0]) drawn++;
                if (most > 4) off++;
            }
            int error = GL11.glGetError();
            check(String.format("%d ticks after they strike %d pixels show 50 bolts, %d of them otherwise, GL error %d", age, drawn, off, error), error == 0 && (age == LIFESPAN ? drawn == 0 : drawn > 100 && off <= Math.max(20, drawn * 0.03))); // Edges the camera's rounding moves, much of the little that shows near the end.
        }
        check("The GPU forgets them after", batches.isEmpty());

        // As many as Automatic Ore Mining has out at once: 250 a tick, a part of them from the player.
        bolts.clear();
        now = 2000;
        Random random = new Random(7);
        for (int tick = 0; tick < LIFESPAN; tick++, now++) strike(random, 215, 35);
        double[] took = new double[2];
        for (int kind = 0; kind < 2; kind++) {
            frame(kind == 1, 0.3F);
            GL11.glFinish();
            long started = System.nanoTime();
            for (int i = 0; i < 20; i++) {
                draw(kind == 1, 0.3F);
                GL11.glFinish();
            }
            took[kind] = (System.nanoTime() - started) / 20e6;
        }
        check(String.format("3000 bolts take %.1f ms a frame, and %.1f ms with BoltRenderer", took[1], took[0]), took[1] * 4 < took[0]);
        System.exit(fails == 0 ? 0 : 1);
    }

    /** From ore to ore around the player, and from the player. */
    @SuppressWarnings("unchecked")
    private static void strike(Random random, int links, int fromPlayer) throws Exception {
        List<List<BoltEffect.BoltQuads>> shapes = new ArrayList<>();
        int[] colors = new int[links + fromPlayer];
        Vec3d head = new Vec3d(100.3, 64 + 1.8, -200.7);
        for (int i = 0; i < colors.length; i++) {
            Vec3d start = head, end = head.add(random.nextGaussian() * 30, -random.nextDouble() * 40, random.nextGaussian() * 30);
            if (i < links) {
                start = end;
                end = start.add(random.nextInt(3) - 1, random.nextInt(2) + 0.65, random.nextInt(3) - 1);
            }
            colors[i] = 0xCC000000 | random.nextInt(0x1000000);
            BoltEffect effect = new BoltEffect(BoltEffect.BoltRenderInfo.electricity().color(Color.argb(colors[i])), start, end, 10).size(0.015F).lifespan(LIFESPAN).spawn(BoltEffect.SpawnFunction.NO_DELAY);
            BoltRenderer.BoltInstance bolt = new BoltRenderer.BoltInstance(effect, new BoltRenderer.Timestamp(now, 0));
            bolts.add(bolt);
            shapes.add((List<BoltEffect.BoltQuads>) get(BoltRenderer.BoltInstance.class, bolt, "renderQuads")); // As each comes out another.
        }
        batches.add(batch.newInstance(shapes, colors, (double) now));
    }

    private static Object get(Class<?> owner, Object object, String name) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(object);
    }

    private static void draw(boolean mine, float partialTicks) {
        GlStateManager.clearColor(0.1F, 0.1F, 0.1F, 1);
        GlStateManager.clear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        if (mine) {
            Lightning.Renderer.render(new RenderWorldLastEvent(null, partialTicks));
            return;
        }
        RenderManager camera = Minecraft.getMinecraft().getRenderManager();
        GlStateManager.pushMatrix();
        GlStateManager.translate(-camera.viewerPosX, -camera.viewerPosY, -camera.viewerPosZ);
        GlStateManager.disableDepth();
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        GlStateManager.disableCull();
        BufferBuilder buffer = Tessellator.getInstance().getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        BoltRenderer.Timestamp time = new BoltRenderer.Timestamp(now, partialTicks);
        for (BoltRenderer.BoltInstance bolt : bolts) if (!bolt.tick(time)) bolt.render(buffer, time);
        Tessellator.getInstance().draw();
        GlStateManager.enableCull();
        GlStateManager.disableBlend();
        GlStateManager.enableTexture2D();
        GlStateManager.enableDepth();
        GlStateManager.popMatrix();
    }

    private static int[] frame(boolean mine, float partialTicks) {
        draw(mine, partialTicks);
        ByteBuffer pixels = BufferUtils.createByteBuffer(WIDTH * HEIGHT * 4);
        GL11.glReadPixels(0, 0, WIDTH, HEIGHT, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels);
        int[] result = new int[WIDTH * HEIGHT];
        pixels.asIntBuffer().get(result);
        return result;
    }

}
