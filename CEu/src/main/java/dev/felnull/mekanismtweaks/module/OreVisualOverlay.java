package dev.felnull.mekanismtweaks.module;

import dev.felnull.mekanismtweaks.misc.OreVisualScan;
import dev.felnull.mekanismtweaks.module.mixin.mekasuit.LetterAdvance;
import dev.felnull.mekanismtweaks.module.mixin.mekasuit.OreVisualScanTimes;
import moremekasuitmodules.client.OreVisualEnhancementClientEvents;
import moremekasuitmodules.client.OreVisualScanClientCache;
import moremekasuitmodules.client.OreVisualScanClientCache.OreCluster;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.culling.ClippingHelper;
import net.minecraft.client.renderer.culling.ClippingHelperImpl;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Draws Ore Visual's outlines and labels as MoreMekaSuitModules does, from what the GPU keeps of them. */
public final class OreVisualOverlay {

    /** Those the client knows. */
    public static final OreVisualClusters clusters = new OreVisualClusters(OreVisualScanClientCache.getClusters());

    private static final int STRIDE = 28; // The cluster's center and when it appears, 4 bytes and 4 shorts.
    private static final double LABEL = 4; // How far a label reaches from its cluster, about 40 letters at the largest scale.
    private static final long BUILD_NANOS = 4_000_000; // A frame's share of a new scan.

    private static final int FAR = 4; // Of ClippingHelper's planes.
    private static final int LINE_WIDTH = 2;

    private final Minecraft minecraft = Minecraft.getMinecraft();
    private final int outlines, labels, average;
    private final Letters letters = new Letters();
    private final List<OreVisualClusters.Region> inView = new ArrayList<>();
    private ByteBuffer vertices = BufferUtils.createByteBuffer(1 << 16);
    private Vec3d camera, eyes, look;
    private long now;
    private int textColor;
    private float opacity = 0.5F;
    private Framebuffer layer, labelSums;

    public OreVisualOverlay(ShaderLoader loader) throws Exception {
        int shown = loader.load(GL20.GL_VERTEX_SHADER, shader("ore_visual_shown.vsh"));
        outlines = link(shown, loader.load(GL20.GL_VERTEX_SHADER, shader("ore_visual_outline.vsh")));
        labels = link(shown, loader.load(GL20.GL_VERTEX_SHADER, shader("ore_visual_label.vsh")), loader.load(GL20.GL_FRAGMENT_SHADER, shader("ore_visual_label.fsh")));
        average = link(loader.load(GL20.GL_FRAGMENT_SHADER, shader("ore_visual_label_average.fsh")));
        ((IReloadableResourceManager) minecraft.getResourceManager()).registerReloadListener(resourceManager -> letters.clear());
    }

    public static void receive(OreVisualScan.Message message) {
        long now = OreVisualClock.now();
        clusters.scan(message, new OreVisualClusters.Scan(now, message.center), OreVisualEnhancementClientEvents::isRemovedClientSide);
        OreVisualScanTimes.setScanCenter(message.center);
        OreVisualScanTimes.setLastUpdateTime(now);
        OreVisualSpheres.addScan(message.center, now);
    }

    public static boolean isSupported() {
        return GLContext.getCapabilities().OpenGL30 && OpenGlHelper.isFramebufferEnabled();
    }

    private static ResourceLocation shader(String name) {
        return new ResourceLocation("mekanismtweaks", "shaders/" + name);
    }

    private static int link(int... shaders) {
        int program = GL20.glCreateProgram();
        for (int shader : shaders) GL20.glAttachShader(program, shader);
        GL20.glLinkProgram(program);
        if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == 0) throw new IllegalStateException(GL20.glGetProgramInfoLog(program, 4096));
        return program;
    }

    /** All in full on a layer of their own, which then covers half of what is behind, however many are over each other. */
    public void draw(float partialTicks, double range, int fallbackColor, int textColor) {
        RenderManager renderManager = minecraft.getRenderManager();
        camera = new Vec3d(renderManager.viewerPosX, renderManager.viewerPosY, renderManager.viewerPosZ);
        eyes = minecraft.player.getPositionEyes(partialTicks);
        look = minecraft.player.getLook(partialTicks).normalize();
        now = OreVisualClock.now();
        this.textColor = textColor;
        letters.prepare();
        build(range);

        inView.clear();
        Frustum frustum = new Frustum(sight());
        frustum.setPosition(camera.x, camera.y, camera.z);
        for (OreVisualClusters.Region region : clusters.regions())
            if (region.buffers != null && frustum.isBoundingBoxInFrustum(region.buffers.bounds)) inView.add(region);

        RenderHelper.disableStandardItemLighting();
        GlStateManager.enableBlend();
        GlStateManager.disableAlpha(); // Which leaves out what shows less than a tenth.
        GlStateManager.disableDepth();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 771);
        drawing(() -> {
            if (layer == null || layer.framebufferWidth != minecraft.displayWidth || layer.framebufferHeight != minecraft.displayHeight) makeLayers();
            layer.framebufferClear();
            layer.bindFramebuffer(true);
            drawOutlines(fallbackColor);
            labelSums.framebufferClear();
            labelSums.bindFramebuffer(true);
            GlStateManager.tryBlendFuncSeparate(1, 1, 1, 1);
            drawLabels();
            layer.bindFramebuffer(true);
            coverWithLabels();
            return null;
        });
        GlStateManager.color(opacity, opacity, opacity, opacity);
        cover(layer);
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.enableDepth();
        GlStateManager.enableAlpha();
        GlStateManager.disableBlend();
    }

    private void makeLayers() {
        if (layer == null) {
            layer = new Framebuffer(minecraft.displayWidth, minecraft.displayHeight, false);
            labelSums = new Framebuffer(minecraft.displayWidth, minecraft.displayHeight, false);
            layer.setFramebufferColor(0, 0, 0, 0);
            labelSums.setFramebufferColor(0, 0, 0, 0);
        } else {
            layer.createBindFramebuffer(minecraft.displayWidth, minecraft.displayHeight);
            labelSums.createBindFramebuffer(minecraft.displayWidth, minecraft.displayHeight);
        }
        labelSums.bindFramebufferTexture(); // Sums go past the 1 where a color ends.
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA16F, labelSums.framebufferTextureWidth, labelSums.framebufferTextureHeight, 0, GL11.GL_RGBA, GL11.GL_FLOAT, (ByteBuffer) null);
    }

    private void drawOutlines(int fallbackColor) {
        GlStateManager.disableTexture2D();
        GlStateManager.glLineWidth(LINE_WIDTH);
        int before = GlStateManager.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        GL20.glUseProgram(outlines);
        GL20.glUniform4f(uniform(outlines, "fallbackColor"), (fallbackColor >> 16 & 0xFF) / 255F, (fallbackColor >> 8 & 0xFF) / 255F, (fallbackColor & 0xFF) / 255F, alpha(fallbackColor) / 255F);
        draw(outlines, GL11.GL_LINES);
        GL20.glUseProgram(before);
        GlStateManager.enableTexture2D();
    }

    /** The camera's, without its far end, which cuts off along a plane the ores in the corners of the chunks loaded. The shaders do without it too. */
    private static ClippingHelper sight() {
        ClippingHelper camera = ClippingHelperImpl.getInstance(), sight = new ClippingHelper();
        System.arraycopy(camera.frustum, 0, sight.frustum, 0, 6);
        sight.frustum[FAR] = new float[]{0, 0, 0, 1};
        return sight;
    }

    /** Adds up the labels, which the average then divides by their weights. */
    private void drawLabels() {
        letters.texture.bindFramebufferTexture();
        int before = GlStateManager.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        GL20.glUseProgram(labels);
        double yaw = Math.toRadians(minecraft.getRenderManager().playerViewY), pitch = Math.toRadians(minecraft.getRenderManager().playerViewX);
        GL20.glUniform3f(uniform(labels, "right"), (float) -Math.cos(yaw), 0, (float) -Math.sin(yaw));
        GL20.glUniform3f(uniform(labels, "down"), (float) (Math.sin(pitch) * Math.sin(yaw)), (float) -Math.cos(pitch), (float) (-Math.sin(pitch) * Math.cos(yaw)));
        GL20.glUniform1f(uniform(labels, "textAlpha"), alpha(textColor) / 255F);
        GL20.glUniform2f(uniform(labels, "lettersSize"), Letters.WIDTH, letters.height);
        GL20.glUniform1(uniform(labels, "widths"), letters.widths);
        GL20.glUniform1(uniform(labels, "advances"), letters.advances);
        GL20.glUniform1(uniform(labels, "places"), letters.places);
        draw(labels, GL11.GL_QUADS);
        GL20.glUseProgram(before);
    }

    /** Where labels are over each other, as much of all as of one, and of a nearer one the more. */
    private void coverWithLabels() {
        int before = GlStateManager.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        GL20.glUseProgram(average);
        GL20.glUniform3f(uniform(average, "color"), (textColor >> 16 & 0xFF) / 255F, (textColor >> 8 & 0xFF) / 255F, (textColor & 0xFF) / 255F);
        cover(labelSums);
        GL20.glUseProgram(before);
    }

    /** Puts a layer, whose colors are times how much they cover already, over what is drawn to. */
    private static void cover(Framebuffer layer) {
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        layer.bindFramebufferTexture();
        GlStateManager.tryBlendFuncSeparate(1, 771, 1, 771);
        BufferBuilder corners = Tessellator.getInstance().getBuffer();
        corners.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        corners.pos(-1, -1, 0).tex(0, 0).endVertex();
        corners.pos(1, -1, 0).tex(1, 0).endVertex();
        corners.pos(1, 1, 0).tex(1, 1).endVertex();
        corners.pos(-1, 1, 0).tex(0, 1).endVertex();
        Tessellator.getInstance().draw();
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
    }

    /** Keeps what the world is drawn to. */
    private static <T> T drawing(Supplier<T> action) {
        int before = GlStateManager.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
        GL11.glPushAttrib(GL11.GL_VIEWPORT_BIT);
        T result = action.get();
        GL11.glPopAttrib();
        OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, before);
        return result;
    }

    private void draw(int program, int mode) {
        GL20.glUniform3f(uniform(program, "look"), (float) look.x, (float) look.y, (float) look.z);
        int origin = uniform(program, "origin"), eyes = uniform(program, "eyes"), time = uniform(program, "time");
        OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.glEnableClientState(GL11.GL_VERTEX_ARRAY);
        GlStateManager.glEnableClientState(GL11.GL_COLOR_ARRAY);
        GlStateManager.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
        for (OreVisualClusters.Region region : inView) {
            BlockPos pos = region.origin;
            GL20.glUniform3f(origin, (float) (pos.getX() - camera.x), (float) (pos.getY() - camera.y), (float) (pos.getZ() - camera.z));
            GL20.glUniform3f(eyes, (float) (this.eyes.x - pos.getX()), (float) (this.eyes.y - pos.getY()), (float) (this.eyes.z - pos.getZ()));
            GL20.glUniform1f(time, now - region.buffers.built);
            OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, mode == GL11.GL_LINES ? region.buffers.outlines : region.buffers.labels);
            GlStateManager.glVertexPointer(4, GL11.GL_FLOAT, STRIDE, 0);
            GlStateManager.glColorPointer(4, GL11.GL_UNSIGNED_BYTE, STRIDE, 16);
            GlStateManager.glTexCoordPointer(4, GL11.GL_SHORT, STRIDE, 20);
            GlStateManager.glDrawArrays(mode, 0, mode == GL11.GL_LINES ? region.buffers.outlineVertices : region.buffers.labelVertices);
        }
        OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, 0);
        GlStateManager.glDisableClientState(GL11.GL_VERTEX_ARRAY);
        GlStateManager.glDisableClientState(GL11.GL_COLOR_ARRAY);
        GlStateManager.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
        GlStateManager.resetColor();
        GlStateManager.color(1, 1, 1, 1);
    }

    private static int uniform(int program, String name) {
        return GL20.glGetUniformLocation(program, name);
    }

    private static int alpha(int color) {
        return color >>> 24 == 0 ? 0xFF : color >>> 24;
    }

    /** Sends what changed to the GPU, the nearest first. */
    private void build(double range) {
        List<OreVisualClusters.Region> changed = new ArrayList<>();
        for (OreVisualClusters.Region region : clusters.regions()) if (region.changed) changed.add(region);
        if (changed.isEmpty()) return;
        BlockPos middle = new BlockPos(eyes).add(-32, -32, -32);
        changed.sort(Comparator.comparingDouble(region -> region.origin.distanceSq(middle)));
        long started = System.nanoTime();
        for (OreVisualClusters.Region region : changed) {
            build(region, range);
            if (System.nanoTime() - started > BUILD_NANOS) return;
        }
    }

    private void build(OreVisualClusters.Region region, double range) {
        region.release();
        region.changed = false;
        if (region.clusters.isEmpty()) return;
        Buffers buffers = region.buffers = new Buffers(now);

        for (OreCluster cluster : region.clusters) {
            float appears = appears(cluster, range);
            int color = cluster.color == 0 ? 0 : cluster.color & 0xFFFFFF | alpha(cluster.color) << 24;
            ((OreVisualClusters.Shown) cluster).nin$outline().forEach((x1, y1, z1, x2, y2, z2) -> {
                outlineVertex(region, cluster, appears, color, x1, y1, z1);
                outlineVertex(region, cluster, appears, color, x2, y2, z2);
                buffers.outlineVertices += 2;
            });
        }
        buffers.outlines = upload();

        for (OreCluster cluster : region.clusters) {
            float appears = appears(cluster, range);
            Letters.Name name = letters.name(cluster.displayName + " ");
            for (int corner = 0; corner < 4; corner++) {
                center(region, cluster, appears);
                vertices.put((byte) (corner >> 1 == 0 ? 0 : 0xFF)).put((byte) (corner == 1 || corner == 2 ? 0xFF : 0)).putShort((short) 0);
                vertices.putShort((short) name.x).putShort((short) name.y).putShort((short) name.width).putShort((short) Math.round(name.advance * 2));
            }
            buffers.labelVertices += 4;
            buffers.include(cluster);
        }
        buffers.labels = upload();
    }

    /** As the scan's wave reaches it. */
    private float appears(OreCluster cluster, double range) {
        OreVisualClusters.Scan scan = ((OreVisualClusters.Shown) cluster).nin$scan();
        double distance = Math.sqrt(cluster.getDistanceSq(scan.center));
        return (float) Math.max(-500, scan.time - now + 2000 * Math.sqrt(MathHelper.clamp((distance - 1.5) / Math.max(1, range - 1.5), 0, 1)));
    }

    private void outlineVertex(OreVisualClusters.Region region, OreCluster cluster, float appears, int color, int x, int y, int z) {
        center(region, cluster, appears);
        vertices.put((byte) (color >> 16)).put((byte) (color >> 8)).put((byte) color).put((byte) (color >>> 24));
        vertices.putShort((short) Math.round((x - cluster.center.x) * 2)).putShort((short) Math.round((y - cluster.center.y) * 2)).putShort((short) Math.round((z - cluster.center.z) * 2)).putShort((short) 0);
    }

    private void center(OreVisualClusters.Region region, OreCluster cluster, float appears) {
        if (vertices.remaining() < STRIDE) {
            ByteBuffer larger = BufferUtils.createByteBuffer(vertices.capacity() * 2);
            vertices.flip();
            vertices = larger.put(vertices);
        }
        vertices.putFloat((float) (cluster.center.x - region.origin.getX())).putFloat((float) (cluster.center.y - region.origin.getY())).putFloat((float) (cluster.center.z - region.origin.getZ())).putFloat(appears);
    }

    private int upload() {
        vertices.flip();
        int buffer = OpenGlHelper.glGenBuffers();
        OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, buffer);
        OpenGlHelper.glBufferData(OpenGlHelper.GL_ARRAY_BUFFER, vertices, GL15.GL_STATIC_DRAW);
        OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, 0);
        vertices.clear();
        return buffer;
    }

    public interface ShaderLoader {

        int load(int type, ResourceLocation location) throws Exception;

    }

    /** A region's vertices on the GPU. */
    static final class Buffers {

        private final long built;
        private int outlines, outlineVertices, labels, labelVertices;
        private AxisAlignedBB bounds;

        private Buffers(long built) {
            this.built = built;
        }

        private void include(OreCluster cluster) {
            for (BlockPos pos : cluster.positions) {
                if (bounds != null && pos.getX() - LABEL >= bounds.minX && pos.getY() - LABEL >= bounds.minY && pos.getZ() - LABEL >= bounds.minZ
                        && pos.getX() + 1 + LABEL <= bounds.maxX && pos.getY() + 1 + LABEL <= bounds.maxY && pos.getZ() + 1 + LABEL <= bounds.maxZ) continue;
                AxisAlignedBB box = new AxisAlignedBB(pos).grow(LABEL);
                bounds = bounds == null ? box : bounds.union(box);
            }
        }

        void delete() {
            OpenGlHelper.glDeleteBuffers(outlines);
            OpenGlHelper.glDeleteBuffers(labels);
        }

    }

    /** The ores' names and the letters of distances, each drawn once with the game's font. */
    private final class Letters {

        private static final int WIDTH = 512, ROW = 10, SCALE = 4; // Texels to a pixel of the font, for those of Unicode and of resource packs.

        private final Map<String, Name> names = new HashMap<>();
        private final FloatBuffer widths = BufferUtils.createFloatBuffer(12), advances = BufferUtils.createFloatBuffer(12), places = BufferUtils.createFloatBuffer(12);
        private Framebuffer texture;
        private int height = 128;
        private int x, y;
        private boolean unicode;

        private void prepare() {
            boolean unicode = minecraft.fontRenderer.getUnicodeFlag();
            if (unicode != this.unicode) clear();
            this.unicode = unicode;
            if (texture == null) redraw();
            if (!names.isEmpty()) return;

            String[] glyphs = new String[12];
            for (int digit = 0; digit < 10; digit++) {
                String number = String.format("%.1f", digit * 1.1);
                glyphs[digit] = number.substring(0, 1);
                glyphs[10] = number.substring(1, 2);
            }
            glyphs[11] = "m";
            for (int i = 0; i < glyphs.length; i++) {
                Name glyph = name(glyphs[i]);
                widths.put(i, glyph.width);
                advances.put(i, glyph.advance);
                places.put(i, glyph.x);
            }
        }

        private Name name(String text) {
            Name known = names.get(text);
            if (known != null) return known;
            int width = minecraft.fontRenderer.getStringWidth(text), cell = Math.min(WIDTH, width + 4);
            if (x + cell > WIDTH) {
                x = 0;
                y += ROW;
            }
            Name name = new Name(x + 1, y, width);
            x += cell;
            if (y + ROW > height) {
                height *= 2;
                redraw();
            }
            draw(() -> name.draw(text));
            names.put(text, name);
            return name;
        }

        private void redraw() {
            if (texture == null) texture = drawing(() -> new Framebuffer(WIDTH * SCALE, height * SCALE, false));
            else drawing(() -> {
                if (texture.framebufferHeight != height * SCALE) texture.createBindFramebuffer(WIDTH * SCALE, height * SCALE);
                else texture.framebufferClear();
                return null;
            });
            draw(() -> names.forEach((text, name) -> name.draw(text)));
        }

        private void draw(Runnable strings) {
            drawing(() -> {
                texture.bindFramebuffer(true);
                GlStateManager.matrixMode(GL11.GL_PROJECTION);
                GlStateManager.pushMatrix();
                GlStateManager.loadIdentity();
                GlStateManager.ortho(0, WIDTH, 0, height, -1, 1);
                GlStateManager.matrixMode(GL11.GL_MODELVIEW);
                GlStateManager.pushMatrix();
                GlStateManager.loadIdentity();
                GlStateManager.enableTexture2D();
                GlStateManager.disableBlend();
                GlStateManager.disableDepth();
                GlStateManager.disableCull();
                strings.run();
                GlStateManager.enableCull();
                GlStateManager.enableDepth();
                GlStateManager.popMatrix();
                GlStateManager.matrixMode(GL11.GL_PROJECTION);
                GlStateManager.popMatrix();
                GlStateManager.matrixMode(GL11.GL_MODELVIEW);
                return null;
            });
        }

        private void clear() {
            names.clear();
            x = y = 0;
            if (texture != null) redraw();
            for (OreVisualClusters.Region region : clusters.regions()) region.release();
        }

        private final class Name {

            private final int x, y, width;
            private float advance;

            private Name(int x, int y, int width) {
                this.x = x;
                this.y = y;
                this.width = width;
            }

            private void draw(String text) {
                FontRenderer font = minecraft.fontRenderer;
                font.drawString(text, x, y, 0xFFFFFFFF);
                advance = ((LetterAdvance) font).getPosX() - x;
            }

        }

    }

}
