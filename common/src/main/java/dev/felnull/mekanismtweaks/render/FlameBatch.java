package dev.felnull.mekanismtweaks.render;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.client.render.MekanismRenderer;
import mekanism.client.render.MekanismRenderer.GlowInfo;
import mekanism.common.entity.EntityFlame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.GlStateManager.DestFactor;
import net.minecraft.client.renderer.GlStateManager.SourceFactor;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

/** Flamethrower's flames drawn together as RenderFlame draws each, which takes four draws a flame, for thousands of them in the air. */
@SideOnly(Side.CLIENT)
public class FlameBatch {

    private static final ResourceLocation TEXTURE = new ResourceLocation("mekanism", "render/Flame.png");
    private static final int SIZE = 4096, VALUES = 7, VERTICES = 16;
    private static final float[] flames = new float[SIZE * VALUES];
    private static int count;
    private static boolean gathering;

    /** As the entities begin to be drawn. */
    public static void start() {
        gathering = true;
    }

    /** As they are drawn, before others are drawn elsewhere, as glowing entities' outlines. */
    public static void finish() {
        gathering = false;
        if (count > 0) draw();
    }

    /** Whether it is left to be drawn with the others. */
    public static boolean add(EntityFlame flame, double x, double y, double z, float partialTick, float alpha, float size) {
        if (!gathering) return false;
        int value = count++ * VALUES;
        flames[value] = (float) x;
        flames[value + 1] = (float) y;
        flames[value + 2] = (float) z;
        flames[value + 3] = flame.prevRotationYaw + (flame.rotationYaw - flame.prevRotationYaw) * partialTick - 90;
        flames[value + 4] = flame.prevRotationPitch + (flame.rotationPitch - flame.prevRotationPitch) * partialTick;
        flames[value + 5] = 0.05625F * (0.8F + size);
        flames[value + 6] = 1 - alpha;
        if (count == SIZE) draw();
        return true;
    }

    private static void draw() {
        GlowInfo glow = MekanismRenderer.enableGlow();
        if (MekanismTweaks.unlitFlame) GlStateManager.disableLighting();
        GlStateManager.disableAlpha();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(SourceFactor.SRC_ALPHA, DestFactor.ONE_MINUS_SRC_ALPHA);
        Minecraft.getMinecraft().getTextureManager().bindTexture(TEXTURE);

        BufferBuilder buffer = Tessellator.getInstance().getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL);
        int each = VERTICES * DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL.getIntegerSize();
        int[] vertices = new int[count * each]; // Added at once, as the buffer takes longer to take each value of each vertex than all the rest.
        for (int flame = 0; flame < count; flame++) {
            int value = flame * VALUES;
            write(vertices, flame * each, flames[value], flames[value + 1], flames[value + 2], flames[value + 3], flames[value + 4], flames[value + 5], flames[value + 6]);
        }
        buffer.addVertexData(vertices);
        Tessellator.getInstance().draw();
        count = 0;

        MekanismRenderer.resetColor();
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        if (MekanismTweaks.unlitFlame) GlStateManager.enableLighting();
        MekanismRenderer.disableGlow(glow);
    }

    /** Four quads through the flame's axis, a quarter of a turn from each other, with both faces of each in two of them. */
    private static void write(int[] vertices, int at, float x, float y, float z, float yaw, float pitch, float scale, float alpha) {
        float toRadians = (float) Math.PI / 180;
        float cosYaw = MathHelper.cos(yaw * toRadians), sinYaw = MathHelper.sin(yaw * toRadians), cosPitch = MathHelper.cos(pitch * toRadians), sinPitch = MathHelper.sin(pitch * toRadians);
        float alongX = cosPitch * cosYaw * scale, alongY = sinPitch * scale, alongZ = -cosPitch * sinYaw * scale; // Of the axis.
        float diagonal = (float) Math.sqrt(0.5F);
        int color = (int) (alpha * 255) << 24 | 0xFFFFFF;
        for (int side = 0; side < 4; side++) {
            float cos = side == 0 || side == 1 ? -diagonal : diagonal, sin = side == 0 || side == 3 ? diagonal : -diagonal; // Of 135, 225, 315 and 45 degrees.
            float acrossX = 2 * scale * (sin * sinYaw - cos * sinPitch * cosYaw), acrossY = 2 * scale * cos * cosPitch, acrossZ = 2 * scale * (sin * cosYaw + cos * sinPitch * sinYaw); // From the axis.
            int normal = normal((sin * sinPitch * cosYaw + cos * sinYaw) * scale) | normal(-sin * cosPitch * scale) << 8 | normal((cos * cosYaw - sin * sinPitch * sinYaw) * scale) << 16; // RenderFlame's, as long as that is large.
            for (int corner = 0; corner < 4; corner++) {
                boolean front = corner == 1 || corner == 2;
                int along = front ? 4 : -12, across = corner >= 2 ? 1 : -1;
                vertices[at++] = Float.floatToRawIntBits(x + along * alongX + across * acrossX);
                vertices[at++] = Float.floatToRawIntBits(y + along * alongY + across * acrossY);
                vertices[at++] = Float.floatToRawIntBits(z + along * alongZ + across * acrossZ);
                vertices[at++] = Float.floatToRawIntBits(front ? 0.5F : 0);
                vertices[at++] = Float.floatToRawIntBits(corner >= 2 ? 5 / 32F : 0);
                vertices[at++] = color;
                vertices[at++] = normal;
            }
        }
    }

    private static int normal(float value) {
        return (byte) (value * 127) & 255;
    }

}
