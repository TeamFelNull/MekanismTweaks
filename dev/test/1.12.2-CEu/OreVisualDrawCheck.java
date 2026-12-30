// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.module.OreVisualClusters;
import dev.felnull.mekanismtweaks.module.OreVisualOverlay;
import mekanism.common.item.armor.ItemMekaSuitHelmet;
import moremekasuitmodules.client.OreVisualEnhancementRenderer;
import moremekasuitmodules.client.OreVisualScanClientCache;
import moremekasuitmodules.common.MekaSuitMoreModules;
import moremekasuitmodules.common.network.to_client.PacketOreVisualScan.OreEntry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.IResourcePack;
import net.minecraft.client.resources.SimpleReloadableResourceManager;
import net.minecraft.client.resources.data.IMetadataSection;
import net.minecraft.client.resources.data.MetadataSerializer;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.Pbuffer;
import org.lwjgl.opengl.PixelFormat;
import org.lwjgl.util.glu.GLU;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** Ore Visual drawn from the GPU's buffers looks as MoreMekaSuitModules draws it, off the screen. What is off is which of two colors on one edge comes last. */
public class OreVisualDrawCheck extends Machines {

    private static final int[] BACKGROUND = {102, 128, 153}; // As frame clears it.
    private static final int WIDTH = 960, HEIGHT = 540;

    private static OreVisualEnhancementRenderer renderer;
    private static EntityPlayerSP player;

    private static class Viewer extends EntityPlayerSP {

        private Viewer() {
            super(null, null, null, null, null);
        }

        @Override
        public float getEyeHeight() {
            return 1.62F;
        }

    }

    /** The game's own files. */
    private static final class Files implements IResourcePack {

        @Override
        public InputStream getInputStream(ResourceLocation location) {
            return OreVisualDrawCheck.class.getResourceAsStream("/assets/" + location.getNamespace() + "/" + location.getPath());
        }

        @Override
        public boolean resourceExists(ResourceLocation location) {
            return getClass().getResource("/assets/" + location.getNamespace() + "/" + location.getPath()) != null;
        }

        @Override
        public Set<String> getResourceDomains() {
            return new HashSet<>(Arrays.asList("minecraft", "mekanismtweaks", "moremekasuitmodules"));
        }

        @Override
        public <T extends IMetadataSection> T getPackMetadata(MetadataSerializer serializer, String section) {
            return null;
        }

        @Override
        public BufferedImage getPackImage() {
            return null;
        }

        @Override
        public String getPackName() {
            return "test";
        }

    }

    public static void main(String[] args) throws Exception {
        System.setProperty("org.lwjgl.librarypath", new File(System.getProperty("natives", "../../../../run/natives/lwjgl2")).getAbsolutePath());
        setUp();
        MekanismTweaks.maxXray = 8;
        Pbuffer screen = new Pbuffer(WIDTH, HEIGHT, new PixelFormat(8, 24, 0), null, null);
        screen.makeCurrent();
        OpenGlHelper.initializeTextures();
        setUpGame();
        checkResize();
        checkFar();

        Random random = new Random(3);
        for (boolean unicode : new boolean[]{false, true}) {
            Minecraft.getMinecraft().fontRenderer.setUnicodeFlag(unicode);
            for (int range : new int[]{8, 40}) {
                String name = (unicode ? "unicode" : "ascii") + "-" + range;
                scan(ores(random, range, range * 30, unicode), 10000);
                look(-30, 20);
                compare(name);
                look(120, -5);
                compare(name + "-side");
                wear(range == 8 ? 3 : 5);
                scan(ores(random, range, range * 30, unicode), 1500);
                compare(name + "-wave");
                wear(8);
            }
        }

        Minecraft.getMinecraft().fontRenderer.setUnicodeFlag(true);
        scan(ores(random, 512, 260000, true), 10000);
        look(-30, 10);
        long started = System.nanoTime(), worst = 0;
        int frames = 0;
        for (; frames < 400; frames++) {
            long frame = System.nanoTime();
            frame(true);
            GL11.glFinish();
            long took = System.nanoTime() - frame;
            if (frames > 0) worst = Math.max(worst, took);
            if (frames > 1 && took < 15e6 && System.nanoTime() - started > 5e9) break;
        }
        double strength = 0;
        for (int[] amount : new int[][]{{64, 4000}, {128, 20000}, {256, 70000}, {512, 260000}}) {
            scan(ores(random, amount[0], amount[1], true), 10000);
            for (long began = System.nanoTime(); System.nanoTime() - began < 4e9; GL11.glFinish()) frame(true); // Until all are sent.
            int[] drawn = pixels("many-" + amount[0]);
            double shown = strength(drawn);
            check(String.format("%d ores within %d: %d pixels cover more than half of what is behind, and those covered are %.0f off it", amount[1], amount[0], covered(drawn), shown), covered(drawn) == 0 && shown > strength * 0.7);
            strength = Math.max(strength, shown);
        }
        System.out.printf("%d clusters: the worst of the first %d frames %.1f ms%n", OreVisualScanClientCache.getClusters().size(), frames, worst / 1e6);
        started = System.nanoTime();
        for (int i = 0; i < 100; i++) {
            look(-30 + i * 3.6F, 10);
            frame(true);
        }
        GL11.glFinish();
        System.out.printf("  a frame then %.2f ms%n", (System.nanoTime() - started) / 1e8);
        started = System.nanoTime();
        frame(false);
        GL11.glFinish();
        System.out.printf("  a frame of MoreMekaSuitModules %.0f ms%n", (System.nanoTime() - started) / 1e6);
        checkPause();
        screen.destroy();
        System.exit(fails == 0 ? 0 : 1);
    }

    private static void setUpGame() throws Exception {
        Minecraft minecraft = (Minecraft) unsafe.allocateInstance(Minecraft.class);
        set(Minecraft.class, "instance", null, minecraft);
        set(Minecraft.class, "thread", minecraft, Thread.currentThread());
        minecraft.gameSettings = (GameSettings) unsafe.allocateInstance(GameSettings.class);
        minecraft.displayWidth = WIDTH;
        minecraft.displayHeight = HEIGHT;
        minecraft.gameSettings.fboEnable = true;
        minecraft.gameSettings.renderDistanceChunks = 8;
        SimpleReloadableResourceManager resources = new SimpleReloadableResourceManager(new MetadataSerializer());
        resources.reloadResources(Collections.singletonList(new Files()));
        set(Minecraft.class, "resourceManager", minecraft, resources);
        TextureManager textures = new TextureManager(resources);
        minecraft.renderEngine = textures;
        minecraft.fontRenderer = new FontRenderer(minecraft.gameSettings, new ResourceLocation("textures/font/ascii.png"), textures, false);
        minecraft.fontRenderer.onResourceManagerReload(resources);
        minecraft.world = (WorldClient) unsafe.allocateInstance(WorldClient.class);
        set(Minecraft.class, "renderManager", minecraft, unsafe.allocateInstance(RenderManager.class));

        player = (EntityPlayerSP) unsafe.allocateInstance(Viewer.class);
        player.inventory = new InventoryPlayer(player);
        wear(8);
        minecraft.player = player;
        renderer = new OreVisualEnhancementRenderer();

        GlStateManager.viewport(0, 0, WIDTH, HEIGHT);
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(516, 0.1F);
        GlStateManager.enableCull();
        GlStateManager.enableDepth();
        GlStateManager.enableTexture2D();
    }

    /** Puts a helmet with the stage of range on. */
    private static void wear(int range) {
        ItemMekaSuitHelmet helmet = new ItemMekaSuitHelmet();
        ItemStack stack = new ItemStack(helmet);
        for (int i = 0; i < 8; i++) helmet.addModule(stack, MekaSuitMoreModules.ORE_VISUAL_ENHANCEMENT_UNIT);
        NBTTagCompound module = stack.getTagCompound().getCompoundTag("mekData").getCompoundTag("modules").getCompoundTag("ore_visual_enhancement_unit");
        module.setBoolean("enabled", true);
        module.setInteger("range", range);
        player.inventory.armorInventory.set(EntityEquipmentSlot.HEAD.getIndex(), stack);
    }

    /** As if it was some time ago. */
    private static void scan(List<OreEntry> ores, long ago) throws Exception {
        OreVisualOverlay.receive(Scans.sent(BlockPos.ORIGIN, Scans.of(ores), null));
        long time = System.currentTimeMillis() - ago;
        set(OreVisualScanClientCache.class, "lastUpdateTime", null, time);
        OreVisualClusters.Scan scan = new OreVisualClusters.Scan(time, BlockPos.ORIGIN);
        for (OreVisualScanClientCache.OreCluster cluster : OreVisualScanClientCache.getClusters()) ((OreVisualClusters.Shown) cluster).nin$scan(scan);
    }

    private static void look(float yaw, float pitch) {
        player.rotationYaw = player.prevRotationYaw = player.rotationYawHead = player.prevRotationYawHead = yaw;
        player.rotationPitch = player.prevRotationPitch = pitch;
        player.prevPosX = player.posX = 3.3;
        player.prevPosY = player.posY = 2.1;
        player.prevPosZ = player.posZ = -1.7;
        RenderManager manager = Minecraft.getMinecraft().getRenderManager();
        manager.viewerPosX = player.posX;
        manager.viewerPosY = player.posY;
        manager.viewerPosZ = player.posZ;
        manager.playerViewY = yaw;
        manager.playerViewX = pitch;
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.loadIdentity();
        GLU.gluPerspective(70, WIDTH / (float) HEIGHT, 0.05F, 1000);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.loadIdentity();
        GlStateManager.rotate(pitch, 1, 0, 0);
        GlStateManager.rotate(yaw + 180, 0, 1, 0);
        GlStateManager.translate(0, -player.getEyeHeight(), 0);
    }

    private static void opacity(float opacity) throws Exception {
        set(OreVisualOverlay.class, "opacity", get(OreVisualEnhancementRenderer.class, renderer, "nin$overlay"), opacity);
    }

    private static void frame(boolean overlay) throws Exception {
        set(OreVisualEnhancementRenderer.class, "nin$failed", renderer, !overlay);
        GlStateManager.clearColor(0.4F, 0.5F, 0.6F, 1);
        GlStateManager.clear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        renderer.renderWorldLast(new RenderWorldLastEvent(null, 1));
    }

    private static void compare(String name) throws Exception {
        for (int i = 0; i < 30; i++) frame(true); // All sent to the GPU, a few milliseconds of them each frame.
        long drawnAt = System.currentTimeMillis();
        opacity(1); // As MoreMekaSuitModules draws them all in full.
        frame(true);
        opacity(0.5F);
        int[] overlay = pixels(name + "-overlay");
        set(OreVisualScanClientCache.class, "lastUpdateTime", null, OreVisualScanClientCache.getLastUpdateTime() + System.currentTimeMillis() - drawnAt); // As long after the scan.
        frame(false);
        int[] original = pixels(name + "-original");
        int drawn = 0, off = 0;
        long difference = 0;
        for (int i = 0; i < original.length; i++) {
            int most = 0;
            for (int shift = 0; shift < 24; shift += 8) most = Math.max(most, Math.abs((overlay[i] >> shift & 0xFF) - (original[i] >> shift & 0xFF)));
            if (original[i] != original[0] || overlay[i] != original[0]) drawn++;
            if (most > 40) off++;
            difference += most;
        }
        int error = GL11.glGetError();
        check(String.format("%s: %d pixels drawn, %.2f%% of them off, %.2f apart on average, GL error %d", name, drawn, 100.0 * off / drawn, difference / (double) drawn, error), drawn > 2000 && off < drawn * 0.05 && error == 0);
    }

    /** Ores past the end of the camera's view, which is a plane, straight ahead and to the side. */
    private static void checkFar() throws Exception {
        List<OreEntry> ores = new ArrayList<>();
        for (int x = -300; x <= 300; x += 20) for (int i = 0; i < 40; i++) ores.add(new OreEntry(new BlockPos(x + i % 8, i / 8, 300), "ore", "Coal Ore", 0xFFFF0000));
        scan(ores, 10000);
        look(0, 0);
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.loadIdentity();
        GLU.gluPerspective(70, WIDTH / (float) HEIGHT, 0.05F, 181);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        for (int i = 0; i < 30; i++) frame(true);
        int[] drawn = pixels("far");
        int ahead = 0, aside = 0;
        for (int i = 0; i < drawn.length; i++) if (drawn[i] != drawn[0]) if (Math.abs(i % WIDTH - WIDTH / 2) < 100) ahead++; else aside++;
        check("Ores past the end of the camera's view are drawn ahead and aside (" + ahead + ", " + aside + ")", ahead > 200 && aside > 200);
    }

    private static void checkPause() throws Exception {
        scan(Collections.emptyList(), 0);
        frame(true);
        Method radius = OreVisualEnhancementRenderer.class.getDeclaredMethod("computeScannerRadius");
        radius.setAccessible(true);
        Thread.sleep(300);
        frame(true);
        set(Minecraft.class, "isGamePaused", Minecraft.getMinecraft(), true);
        float paused = (float) radius.invoke(renderer);
        Thread.sleep(300);
        check("A sphere stays at " + paused + " while the game is paused", (float) radius.invoke(renderer) == paused && paused > 0);
        set(Minecraft.class, "isGamePaused", Minecraft.getMinecraft(), false);
        Thread.sleep(300);
        check("And grows on from there", (float) radius.invoke(renderer) > paused);
    }

    /** The window grows with a sphere on its way, whose depth texture is as large as the window was. */
    private static void checkResize() throws Exception {
        Minecraft minecraft = Minecraft.getMinecraft();
        Framebuffer window = new Framebuffer(WIDTH / 2, HEIGHT / 2, true);
        set(Minecraft.class, "framebuffer", minecraft, window);
        set(Minecraft.class, "renderViewEntity", minecraft, player);
        look(-30, 20);
        for (int grown = 0; grown < 2; grown++) {
            if (grown == 1) window.createBindFramebuffer(WIDTH, HEIGHT);
            for (int i = 0; i < 2; i++) {
                scan(Collections.emptyList(), 100);
                window.bindFramebuffer(true);
                renderer.onRenderTick(new TickEvent.RenderTickEvent(TickEvent.Phase.START, 1));
                frame(true);
            }
        }
        check("A sphere is on its way", (int) get(OreVisualEnhancementRenderer.class, renderer, "framebufferDepthTexture") != 0);
        GlStateManager.clearColor(1, 0, 0, 1); // As the next frame starts.
        GlStateManager.clear(GL11.GL_COLOR_BUFFER_BIT);
        FloatBuffer corner = BufferUtils.createFloatBuffer(4);
        GL11.glReadPixels(WIDTH - 1, HEIGHT - 1, 1, 1, GL11.GL_RGBA, GL11.GL_FLOAT, corner);
        check("The window grown with it is drawn to its corner (" + corner.get(0) + ")", corner.get(0) == 1);
        window.unbindFramebuffer();
        GlStateManager.viewport(0, 0, WIDTH, HEIGHT);
        set(Minecraft.class, "framebuffer", minecraft, null);
        set(Minecraft.class, "renderViewEntity", minecraft, null);
    }

    /** How many pixels are further from the background than anything over half of it. */
    private static int covered(int[] pixels) {
        int covered = 0;
        for (int pixel : pixels) for (int i = 0; i < 3; i++) {
            int color = pixel >> 16 - 8 * i & 0xFF, half = BACKGROUND[i] / 2;
            if (color < half - 1 || color > half + 129) {
                covered++;
                break;
            }
        }
        return covered;
    }

    /** How far from the background what differs from it is on average. */
    private static double strength(int[] pixels) {
        long off = 0, differ = 0;
        for (int pixel : pixels) {
            int most = 0;
            for (int i = 0; i < 3; i++) most = Math.max(most, Math.abs((pixel >> 16 - 8 * i & 0xFF) - BACKGROUND[i]));
            if (most <= 1) continue;
            off += most;
            differ++;
        }
        return off / (double) differ;
    }

    private static int[] pixels(String name) throws Exception {
        ByteBuffer buffer = BufferUtils.createByteBuffer(WIDTH * HEIGHT * 4);
        GL11.glReadPixels(0, 0, WIDTH, HEIGHT, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buffer);
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < HEIGHT; y++) for (int x = 0; x < WIDTH; x++) {
            int at = (y * WIDTH + x) * 4;
            image.setRGB(x, HEIGHT - 1 - y, (buffer.get(at) & 0xFF) << 16 | (buffer.get(at + 1) & 0xFF) << 8 | buffer.get(at + 2) & 0xFF);
        }
        ImageIO.write(image, "png", new File(name + ".png"));
        return image.getRGB(0, 0, WIDTH, HEIGHT, null, 0, WIDTH);
    }

    private static List<OreEntry> ores(Random random, int spread, int count, boolean unicode) {
        String[] names = unicode ? new String[]{"石炭鉱石", "鉄鉱石", "Gold Ore"} : new String[]{"Coal Ore", "Iron Ore", "Gold Ore"};
        int[] colors = {0xFF303030, 0xFFD8AF93, 0};
        Map<BlockPos, OreEntry> ores = new LinkedHashMap<>();
        while (ores.size() < count) {
            int ore = random.nextInt(names.length);
            BlockPos pos = new BlockPos(random.nextInt(spread * 2) - spread, random.nextInt(Math.min(100, spread * 2)) - Math.min(50, spread), random.nextInt(spread * 2) - spread);
            for (int i = random.nextInt(8); i >= 0 && ores.size() < count; i--) {
                ores.putIfAbsent(pos, new OreEntry(pos, "ore" + ore, names[ore], colors[ore]));
                pos = pos.offset(EnumFacing.VALUES[random.nextInt(6)]);
            }
        }
        return new ArrayList<>(ores.values());
    }

    private static Object get(Class<?> owner, Object object, String name) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(object);
    }

}
