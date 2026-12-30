package dev.felnull.mekanismtweaks.render;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.client.render.MekanismRenderer;
import mekanism.common.entity.EntityFlame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.MathHelper;
import org.lwjgl.opengl.GL11;

/** Flamethrower's flames drawn together as RenderFlame draws each, which takes four draws a flame, for thousands of them in the air. */
@SideOnly(Side.CLIENT)
public class FlameBatch {

    private static final ResourceLocation TEXTURE = new ResourceLocation("mekanism", "render/Flame.png");
    private static final int SIZE = 4096, VALUES = 7;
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
        MekanismRenderer.glowOn();
        if (!MekanismTweaks.unlitFlame) { // As LightingFlamethrower.
            GL11.glPopAttrib();
            GL11.glPushAttrib(GL11.GL_LIGHTING_BIT);
        }
        MekanismRenderer.blendOn();
        Minecraft.getMinecraft().getTextureManager().bindTexture(TEXTURE);

        Tessellator buffer = Tessellator.instance;
        buffer.startDrawingQuads();
        for (int value = 0; value < count * VALUES; value += VALUES)
            write(buffer, flames[value], flames[value + 1], flames[value + 2], flames[value + 3], flames[value + 4], flames[value + 5], flames[value + 6]);
        buffer.draw();
        count = 0;

        GL11.glColor4f(1, 1, 1, 1);
        MekanismRenderer.glowOff();
        MekanismRenderer.blendOff();
    }

    /** Four quads through the flame's axis, a quarter of a turn from each other, with both faces of each in two of them. */
    private static void write(Tessellator buffer, float x, float y, float z, float yaw, float pitch, float scale, float alpha) {
        float toRadians = (float) Math.PI / 180;
        float cosYaw = MathHelper.cos(yaw * toRadians), sinYaw = MathHelper.sin(yaw * toRadians), cosPitch = MathHelper.cos(pitch * toRadians), sinPitch = MathHelper.sin(pitch * toRadians);
        float diagonal = (float) Math.sqrt(0.5F);
        buffer.setColorRGBA_F(1, 1, 1, alpha);
        for (int side = 0; side < 4; side++) {
            float cos = side == 0 || side == 1 ? -diagonal : diagonal, sin = side == 0 || side == 3 ? diagonal : -diagonal; // Of 135, 225, 315 and 45 degrees.
            float normalX = sin * sinPitch * cosYaw + cos * sinYaw, normalY = -sin * cosPitch, normalZ = -sin * sinPitch * sinYaw + cos * cosYaw;
            buffer.setNormal(normalX * scale, normalY * scale, normalZ * scale); // RenderFlame's, as long as that is large.
            for (int corner = 0; corner < 4; corner++) {
                boolean front = corner == 1 || corner == 2, top = corner >= 2;
                float along = (front ? 4 : -12) * scale, across = (top ? 2 : -2) * scale; // Of the axis, and from it.
                float level = along * cosPitch - across * cos * sinPitch, height = along * sinPitch + across * cos * cosPitch, aside = across * sin;
                buffer.addVertexWithUV(x + level * cosYaw + aside * sinYaw, y + height, z - level * sinYaw + aside * cosYaw, front ? 0.5 : 0, top ? 5 / 32.0 : 0);
            }
        }
    }

}
