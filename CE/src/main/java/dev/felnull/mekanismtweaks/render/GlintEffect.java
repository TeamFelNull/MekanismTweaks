package dev.felnull.mekanismtweaks.render;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.render.mixin.GlintAtlasIcons;
import dev.felnull.mekanismtweaks.render.mixin.GlintModelBox;
import mekanism.client.render.ModelCustomArmor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.model.PositionTextureVertex;
import net.minecraft.client.model.TexturedQuad;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.IOException;
import java.io.InputStream;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The glint on items and worn equipment, for whatever makes an item glint, not only enchantments.
 */
@SideOnly(Side.CLIENT)
public class GlintEffect {

    /** What a layer of the glint flows: the glint texture, which models may not bind over, or the textures they bind themselves. */
    public enum Layer {
        GLINT, OWN
    }

    private static final ResourceLocation GLINT = new ResourceLocation("textures/misc/enchanted_item_glint.png");
    private static final float[] OWN_COLOR = {1, 1, 1}, VANILLA_ARMOR_COLOR = {0.38F, 0.19F, 0.608F}, VANILLA_ITEM_COLOR = {0.5F, 0.25F, 0.8F};
    public static Layer layer; // The layer being drawn, null when none; only the client's render thread uses it.
    private static boolean drawing; // Drawing icons of vanilla's items again (startIcon), as textures of their own already, which drawPart, drawIcons and callList leave as they are.
    private static ResourceLocation texture = TextureMap.LOCATION_BLOCKS_TEXTURE; // The texture last bound besides the glint's, the model's own.
    private static final List<BakedQuad> QUADS = new ArrayList<>();
    public static ItemStack vanillaItem; // The item vanilla draws the glint of (GlintVanilla), for its colors.
    public static Runnable mekanismItem; // Draws the Mekanism 3D item vanilla draws the glint of (Glint), for each pass.
    private static float[] startColor = OWN_COLOR; // The color the layer starts in (begin).
    private static final float[] ICON_COLOR = new float[3];
    private static final float[] ARMOR_COLOR = new float[3]; // The color vanilla sets for a pass of the glint on worn armor (renderArmor).
    private static final float[] SAVED_COLOR = new float[4]; // The color before the layer, set again by end.
    private static final FloatBuffer CURRENT_COLOR = BufferUtils.createFloatBuffer(16); // GL11.glGetFloat takes 16.
    private static final FloatBuffer CONSTANT_COLOR = BufferUtils.createFloatBuffer(4);
    private static boolean flowing; // In renderLayer, or renderArmor's own texture's layer, whose texture matrix FLOW is.
    private static float tiling; // GlintVanillaOwnTextureArmorScale in renderArmor's own texture's layer; 0 in renderLayer, which stretches by the texture's declared size.
    private static final FloatBuffer FLOW = BufferUtils.createFloatBuffer(16); // The layer's texture matrix.
    private static final Map<ResourceLocation, OwnTexture> OWN_TEXTURES = new HashMap<>();
    private static final Map<TextureAtlasSprite, Map<Long, IconArea>> AREAS = new HashMap<>(); // The areas of icons the glint has flowed, by their pixel edges.
    private static final Map<TextureMap, BufferedImage> ATLAS_IMAGES = new HashMap<>(); // Each atlas as read back (iconPixels).
    private static final Map<Integer, TextureAtlasSprite> LIST_ICONS = new HashMap<>(); // The icon each display list compiled from an atlas reads, null for several.
    private static final Map<Integer, float[]> LIST_BOUNDS = new HashMap<>(); // The texture coordinates each of those lists reads within (widen).
    private static final float[] BOUNDS = new float[4];
    private static int compiling; // The display list being compiled, 0 when none.
    private static boolean glinted; // GlintMekanismOwnTextureGlint as the own textures were made.

    static {
        ((IReloadableResourceManager) Minecraft.getMinecraft().getResourceManager()).registerReloadListener(manager -> forget());
    }

    /** Draws a Mekanism item (Glint), then its glint over it in two passes of each layer. */
    public static void renderItem(ItemStack stack, Runnable render) {
        GL11.glPushMatrix(); // Mekanism's renderers leave their translations and rotations on the matrix.
        render.run();
        GL11.glPopMatrix();
        if (!stack.hasEffect()) return;
        startItemGlint();
        for (int pass = 0; pass < 2; pass++) renderMekanismPass(pass, render, VANILLA_ARMOR_COLOR);
        endItemGlint();
    }

    /**
     * Called for each of vanilla's two passes of the glint on a Mekanism 3D item (Glint), in place of drawing its model, with vanilla's [color] there:
     * its purple, or another mod's, as Quark's runes and Random Things give. Its glint is drawn as on its worn armor, in armor's purple for item's.
     */
    public static void renderMekanismItemPass(int color) {
        GL11.glGetFloat(GL11.GL_TEXTURE_MATRIX, FLOW);
        int pass = FLOW.get(1) < 0 ? 0 : 1; // Vanilla turns its first pass by -50 degrees and the second by 10.
        for (int i = 0; i < 3; i++) ARMOR_COLOR[i] = (color >> 16 - 8 * i & 255) / 255F * VANILLA_ARMOR_COLOR[i] / VANILLA_ITEM_COLOR[i];
        renderMekanismPass(pass, mekanismItem, ARMOR_COLOR);
        GL11.glMatrixMode(GL11.GL_TEXTURE); // Vanilla pops its texture matrix next.
    }

    /** Called for each of vanilla's two passes of the glint on worn armor, [pass] the one drawn now. Mekanism's is drawn as its 3D items. */
    public static void renderArmor(ModelBase model, int pass, Runnable render) {
        if (model instanceof ModelCustomArmor) {
            GL11.glGetFloat(GL11.GL_CURRENT_COLOR, CURRENT_COLOR);
            for (int i = 0; i < 3; i++) ARMOR_COLOR[i] = CURRENT_COLOR.get(i);
            renderMekanismPass(pass, render, ARMOR_COLOR); // In the color vanilla sets for the pass, or other mods do, as Quark's runes and Random Things.
            return;
        }
        float scale = MekanismTweaks.glintVanillaArmorScale;
        GL11.glMatrixMode(GL11.GL_TEXTURE);
        GL11.glPushMatrix();
        GL11.glScalef(scale, scale, scale);
        GL11.glGetFloat(GL11.GL_TEXTURE_MATRIX, FLOW);
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        render.run(); // Vanilla's as it is, in the color other mods may give it, as Quark's runes and Random Things.
        if (MekanismTweaks.glintVanillaOwnTexture) { // The model's own texture too, flowing as vanilla's glint does.
            tiling = MekanismTweaks.glintVanillaOwnTextureArmorScale;
            float flow = tiling * MekanismTweaks.glintVanillaOwnTextureArmorSpeed; // Vanilla's offset, as fast on the model at any scale.
            FLOW.put(12, FLOW.get(12) * flow).put(13, FLOW.get(13) * flow);
            Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
            begin(Layer.OWN, ownStart(VANILLA_ARMOR_COLOR));
            flowing = true;
            render.run();
            tiling = 0;
            flowing = false;
            end();
            Minecraft.getMinecraft().getTextureManager().bindTexture(GLINT); // Vanilla binds it once for both passes.
        }
        GL11.glMatrixMode(GL11.GL_TEXTURE);
        GL11.glPopMatrix();
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
    }

    /** One of the two passes of the glint on Mekanism's worn equipment and 3D items, with each of the glint texture and their own, starting in [color]. */
    private static void renderMekanismPass(int pass, Runnable render, float[] color) {
        if (MekanismTweaks.glintMekanismGlintTexture) renderLayer(Layer.GLINT, pass, MekanismTweaks.glintMekanismGlintTextureScale, MekanismTweaks.glintMekanismGlintTextureSpeed, color, render);
        if (MekanismTweaks.glintMekanismOwnTexture) renderLayer(Layer.OWN, pass, MekanismTweaks.glintMekanismOwnTextureScale, MekanismTweaks.glintMekanismOwnTextureSpeed, color, render);
    }

    /** Draws the model with the layer flowing as on vanilla armor, the texture [scale] times as large and [speed] times as fast, starting in [color]. */
    private static void renderLayer(Layer drawn, int pass, float scale, float speed, float[] color, Runnable render) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(drawn == Layer.OWN ? texture : GLINT); // Either may be bound, by the model or by the layer before.
        GL11.glMatrixMode(GL11.GL_TEXTURE);
        GL11.glPushMatrix();
        GL11.glLoadIdentity(); // Worn armor comes with vanilla's flow.
        int angle = 30 - pass * 60;
        double ticks = Minecraft.getSystemTime() / 50D * speed;
        double flow = ticks * (0.001 + pass * 0.003) * 20 * scale; // Vanilla armor translates by this along the rotated axis.
        double u = -flow * Math.sin(Math.toRadians(angle)), v = flow * Math.cos(Math.toRadians(angle));
        GL11.glTranslatef((float) (u - Math.floor(u)), (float) (v - Math.floor(v)), 0); // The same offset less whole textures, small enough for float.
        GL11.glScalef(scale, scale, scale);
        GL11.glRotatef(angle, 0, 0, 1);
        GL11.glGetFloat(GL11.GL_TEXTURE_MATRIX, FLOW);
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        begin(drawn, drawn == Layer.OWN ? ownStart(color) : color);
        flowing = true;
        render.run();
        flowing = false;
        end();
        GL11.glPopMatrix();
        GL11.glMatrixMode(GL11.GL_TEXTURE);
        GL11.glPopMatrix();
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
    }

    /**
     * Called after each of vanilla's two passes of the glint on an item it draws (GlintVanilla), for that of its own icons
     * too: the faces drawn again in runs by icon and color, read from 0 to 1 over the icon (startIcon).
     */
    public static void renderVanillaItem(IBakedModel model) {
        if (!MekanismTweaks.glintVanillaOwnTexture) return;
        GL11.glGetFloat(GL11.GL_TEXTURE_MATRIX, FLOW);
        int pass = FLOW.get(1) < 0 ? 0 : 1; // Vanilla turns its first pass by -50 degrees and the second by 10.
        QUADS.clear();
        QUADS.addAll(model.getQuads(null, null, 0));
        for (EnumFacing face : EnumFacing.VALUES) QUADS.addAll(model.getQuads(null, face, 0));
        BufferBuilder buffer = Tessellator.getInstance().getBuffer();
        for (int from = 0, to = 0; from < QUADS.size(); from = to) {
            TextureAtlasSprite icon = QUADS.get(from).getSprite();
            int tint = quadColor(QUADS.get(from));
            startIcon(icon, pass, pass == 1, icon.getMaxU() - icon.getMinU(), icon.getMaxV() - icon.getMinV(), tint, false); // As much of what vanilla's glint reads as the icon spans.
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
            for (; to < QUADS.size() && QUADS.get(to).getSprite() == icon && quadColor(QUADS.get(to)) == tint; to++) {
                BakedQuad quad = QUADS.get(to);
                int[] data = quad.getVertexData();
                int size = quad.getFormat().getIntegerSize(), uv = quad.getFormat().getUvOffsetById(0) / 4; // The position comes first.
                for (int at = 0; at < data.length; at += size)
                    buffer.pos(Float.intBitsToFloat(data[at]), Float.intBitsToFloat(data[at + 1]), Float.intBitsToFloat(data[at + 2]))
                            .tex(icon.getUnInterpolatedU(Float.intBitsToFloat(data[at + uv])) / 16, icon.getUnInterpolatedV(Float.intBitsToFloat(data[at + uv + 1])) / 16)
                            .endVertex();
            }
            Tessellator.getInstance().draw();
            endIcon();
        }
        Minecraft.getMinecraft().getTextureManager().bindTexture(GLINT); // Vanilla binds it once for both passes.
    }

    /** The color the item vanilla draws the glint of colors [quad] in, as renderQuads has it. */
    private static int quadColor(BakedQuad quad) {
        return quad.hasTintIndex() && vanillaItem != null ? Minecraft.getMinecraft().getItemColors().colorMultiplier(vanillaItem, quad.getTintIndex()) : 0xFFFFFF;
    }

    /** Sets up the glint over a Mekanism item as vanilla's renderEffect does. */
    private static void startItemGlint() {
        GlStateManager.depthMask(false);
        GlStateManager.depthFunc(GL11.GL_EQUAL);
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_COLOR, GlStateManager.DestFactor.ONE);
    }

    /** Sets back what startItemGlint set, as renderEffect does, which the item renderer expects. */
    private static void endItemGlint() {
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.enableLighting();
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GlStateManager.depthMask(true);
        Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
    }

    private static void bindTexture(int id) {
        GlStateManager.bindTexture(id);
    }

    /** Sets the color, also in GL when GlStateManager keeps it already, which vertex colors drawn since may have changed. */
    private static void color(float red, float green, float blue, float alpha) {
        GlStateManager.resetColor();
        GlStateManager.color(red, green, blue, alpha);
    }

    /**
     * Starts drawing [icon] in the own texture's layer of a [pass] of vanilla's glint on items, as a texture of its own
     * (IconArea) flowing as flowIcon, until endIcon; the icon around it in the atlas would flow over it otherwise. It starts in
     * the purple of 1.12.2's renderEffect times the color the item draws the icon in, [tint] (RGB), and is drawn in the blend
     * of renderEffect, adding the square of the color; [squared] where it adds the color as is, the color and the icon squared.
     */
    private static void startIcon(TextureAtlasSprite icon, int pass, boolean backward, float width, float height, int tint, boolean squared) {
        checkGlinted();
        float[] start = ownStart(VANILLA_ITEM_COLOR);
        for (int i = 0; i < 3; i++) {
            ICON_COLOR[i] = start[i] * (tint >> 16 - i * 8 & 255) / 255;
            if (squared) ICON_COLOR[i] *= ICON_COLOR[i];
        }
        begin(Layer.OWN, ICON_COLOR);
        IconArea area = area(icon, 0, 0, icon.getIconWidth(), icon.getIconHeight());
        bindTexture((squared ? area.squared() : area.texture).getGlTextureId());
        flowIcon(pass, backward, width, height);
        drawing = true;
    }

    private static void endIcon() {
        drawing = false;
        GL11.glPopMatrix();
        end();
    }

    /**
     * Pushes the texture matrix, in the mode vanilla's glint is drawn in, for an icon in a [pass] of vanilla's glint, whose map
     * FLOW is, for icon coordinates 0 to 1 where the icon spans [width] by [height] of what vanilla reads: turned or slanted and
     * scaled as vanilla's, times GlintVanillaOwnTextureItemScale, around the icon's middle so that what shows passes through
     * it, and moving GlintVanillaOwnTextureItemSpeed times as fast to the eye as vanilla's, [backward] as its second pass.
     */
    private static void flowIcon(int pass, boolean backward, float width, float height) {
        float scale = MekanismTweaks.glintVanillaOwnTextureItemScale;
        double period = 3000 + pass * 1873, flow = Minecraft.getSystemTime() * (double) MekanismTweaks.glintVanillaItemSpeed * MekanismTweaks.glintVanillaItemScale * scale * MekanismTweaks.glintVanillaOwnTextureItemSpeed / period % 1; // As vanilla's, wrapping by a whole icon at any scale.
        FLOW.put(12, 0).put(13, 0);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glTranslatef(0.5F + (float) (backward ? -flow : flow), 0.5F, 0);
        GL11.glScalef(scale, scale, 1);
        GL11.glMultMatrix(FLOW);
        GL11.glScalef(width, height, 1);
        GL11.glTranslatef(-0.5F, -0.5F, 0);
    }

    /**
     * Starts drawing a layer, from [start]. Models color their parts themselves, so while it is drawn its color is the
     * texture's times a constant color (tint), whatever the current color, which starts as [start] until a model sets it.
     */
    private static void begin(Layer drawn, float[] start) {
        layer = drawn;
        startColor = start;
        GL11.glGetFloat(GL11.GL_CURRENT_COLOR, CURRENT_COLOR);
        for (int i = 0; i < 4; i++) SAVED_COLOR[i] = CURRENT_COLOR.get(i);
        color(start[0], start[1], start[2], 1);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL13.GL_COMBINE);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_COMBINE_RGB, GL11.GL_MODULATE);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE0_RGB, GL11.GL_TEXTURE);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE1_RGB, GL13.GL_CONSTANT);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_COMBINE_ALPHA, GL11.GL_REPLACE);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE0_ALPHA, GL11.GL_TEXTURE);
        tint(true);
    }

    private static void end() {
        layer = null;
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL11.GL_MODULATE);
        color(SAVED_COLOR[0], SAVED_COLOR[1], SAVED_COLOR[2], SAVED_COLOR[3]);
    }

    /**
     * The color the own texture's layer starts each pass in: vanilla's [purple] there with GlintMekanismOwnTexturePurple, as
     * vanilla draws Mekanism's armor, until a model sets its own color (tint); otherwise the textures' own colors.
     */
    private static float[] ownStart(float[] purple) {
        return MekanismTweaks.glintMekanismOwnTexturePurple ? purple : OWN_COLOR;
    }

    /**
     * Colors the glint by the current color a model draws in, the starting one while it has set none. The glint adds the
     * square of its color, so it is darkened by the root of the alpha to glint as translucently as the part is drawn. The glint
     * texture's layer keeps vanilla's purple; in the own texture's, the color a model sets for its [part] takes over from the
     * starting one, as on Mekanism's armor, while the color an atlas's draw comes in, such as a block's tint, tints it.
     */
    private static void tint(boolean part) {
        GL11.glGetFloat(GL11.GL_CURRENT_COLOR, CURRENT_COLOR);
        boolean set = CURRENT_COLOR.get(0) != startColor[0] || CURRENT_COLOR.get(1) != startColor[1] || CURRENT_COLOR.get(2) != startColor[2];
        float shade = (float) Math.sqrt(CURRENT_COLOR.get(3));
        for (int i = 0; i < 3; i++) CONSTANT_COLOR.put(i, (layer == Layer.GLINT ? startColor[i] : CURRENT_COLOR.get(i) * (part || !set ? 1 : startColor[i])) * shade);
        CONSTANT_COLOR.put(3, 1);
        GL11.glTexEnv(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_COLOR, CONSTANT_COLOR);
    }

    /** Called as a texture is bound (GlintTexture), to know the model's own. */
    public static void bound(ResourceLocation resource) {
        if (!resource.equals(GLINT)) texture = resource;
    }

    /**
     * Called as each part of a model is drawn (GlintTextureSize), to color the glint as the part (tint). Of the model's own
     * texture, only the area its parts use flows (OwnTexture).
     */
    public static void drawPart(ModelRenderer part, ModelBase model) {
        if (layer == null || drawing) return;
        tint(true);
        OwnTexture own = null;
        if (layer == Layer.OWN) {
            checkGlinted();
            own = OWN_TEXTURES.computeIfAbsent(texture, OwnTexture::new);
            if (own.models.add(model)) own.cover(model);
            if (own.repeated != null) bindTexture(own.repeated.getGlTextureId());
        }
        if (!flowing) return;

        float u = own == null ? 0.5F : (own.minU + own.maxU) / 2, v = own == null ? 0.5F : (own.minV + own.maxV) / 2;
        if (tiling > 0) flowOver(tiling, tiling, u, v);
        else flowOver(part.textureWidth / 128, part.textureHeight / 64, u, v); // As over the 128x64 textures most of Mekanism's models lay out.
    }

    /** Binds the model's own texture again after textures of its icons. */
    private static void rebind() {
        bindTexture(Minecraft.getMinecraft().getTextureManager().getTexture(texture).getGlTextureId());
    }

    /**
     * Flows the layer over a texture, around [u] and [v] of it, so that what shows passes through there (the middle of the
     * area flowing), stretched [x] by [y] times. Texture coordinates run over the whole texture, so on one laid out larger the
     * glint flows more coarsely unless stretched by the size.
     */
    private static void flowOver(float x, float y, float u, float v) {
        GL11.glMatrixMode(GL11.GL_TEXTURE);
        GL11.glLoadIdentity();
        GL11.glTranslatef(u, v, 0);
        GL11.glMultMatrix(FLOW);
        GL11.glScalef(x, y, 1);
        GL11.glTranslatef(-u, -v, 0);
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
    }

    /** Called as a display list starts compiling (GlintAtlasList), to know the icon its draws read (recordIcons). */
    public static void startList(int list) {
        compiling = list;
        LIST_ICONS.remove(list);
        LIST_BOUNDS.remove(list);
    }

    public static void endList() {
        compiling = 0;
    }

    /** Whether draws in [mode] now tell the icon of the display list compiling (GlintAtlas): those reading an atlas. */
    public static boolean recordsIcons(int mode) {
        if (compiling != 0 && GL11.glGetInteger(GL11.GL_LIST_INDEX) != compiling) compiling = 0; // Ended by GL11 itself, which endList does not see, as some of Mekanism's renderers do.
        return compiling != 0 && (mode == GL11.GL_QUADS || mode == GL11.GL_TRIANGLES) && atlas(texture) != null;
    }

    /** Keeps the icon the faces of a draw for the display list compiling read, or null for several, and where in it they read. */
    public static void recordIcons(int[] data, int vertices, int size, int uv, int mode) {
        TextureMap atlas = atlas(texture);
        int corners = mode == GL11.GL_QUADS ? 4 : 3;
        for (int at = 0; at < vertices; at += corners) {
            TextureAtlasSprite icon = iconAt(atlas, data, at * size + uv, size, corners, LIST_ICONS.get(compiling));
            if (!LIST_ICONS.containsKey(compiling)) LIST_ICONS.put(compiling, icon);
            else if (LIST_ICONS.get(compiling) != icon) {
                LIST_ICONS.put(compiling, null);
                return;
            }
        }
        widen(LIST_BOUNDS.computeIfAbsent(compiling, list -> new float[] {1, 1, 0, 0}), data, 0, vertices, size, uv);
    }

    /**
     * Called as a display list is drawn (GlintAtlasList). While a layer is drawn, a list compiled from one atlas icon flows over
     * it as drawIcons does; one reading several cannot, and the own texture's layer leaves it out. False to draw it as it is.
     */
    public static boolean callList(int list, Runnable call) {
        if (layer == null || drawing || !LIST_ICONS.containsKey(list)) return false;
        TextureAtlasSprite icon = LIST_ICONS.get(list);
        if (icon == null) return layer == Layer.OWN;

        if (layer == Layer.OWN) checkGlinted();
        tint(false);
        GL11.glMatrixMode(GL11.GL_TEXTURE);
        GL11.glPushMatrix();
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        flowOver(area(icon, LIST_BOUNDS.get(list)));
        call.run();
        GL11.glMatrixMode(GL11.GL_TEXTURE);
        GL11.glPopMatrix();
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        if (layer == Layer.OWN) rebind();
        return true;
    }

    /** Whether draws in [mode] now go by icon (GlintAtlas): while a layer is drawn with an atlas, but not into a display list, which keeps what it is drawn with. */
    public static boolean drawsIcons(int mode) {
        return layer != null && !drawing && compiling == 0 && (mode == GL11.GL_QUADS || mode == GL11.GL_TRIANGLES) && atlas(texture) != null && GL11.glGetInteger(GL11.GL_LIST_INDEX) == 0;
    }

    /**
     * Draws the [vertices] of a draw in [mode], [size] ints each with the texture coordinates at [uv], in runs of faces by the
     * icon they read, each flowing over the area of its icon it reads alone (flowOver). [draw] sends a run again from [data].
     */
    public static void drawIcons(int[] data, int vertices, int size, int uv, int mode, Draw draw) {
        TextureMap atlas = atlas(texture);
        int corners = mode == GL11.GL_QUADS ? 4 : 3;
        if (layer == Layer.OWN) checkGlinted();
        tint(false);
        GL11.glMatrixMode(GL11.GL_TEXTURE);
        GL11.glPushMatrix();
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        TextureAtlasSprite icon = null;
        for (int at = 0, from = 0; at <= vertices; at += corners) {
            TextureAtlasSprite next = at < vertices ? iconAt(atlas, data, at * size + uv, size, corners, icon) : null;
            if (next == icon && at < vertices) continue;

            if (icon != null) { // Faces reading no icon are left out.
                BOUNDS[0] = BOUNDS[1] = 1;
                BOUNDS[2] = BOUNDS[3] = 0;
                widen(BOUNDS, data, from, at, size, uv);
                flowOver(area(icon, BOUNDS));
                draw.draw(from, at - from);
            }
            icon = next;
            from = at;
        }
        GL11.glMatrixMode(GL11.GL_TEXTURE);
        GL11.glPopMatrix();
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        if (layer == Layer.OWN) rebind();
    }

    /**
     * Flows the layer over [area] of an icon alone, around its middle, for texture coordinates in the atlas: as large as in
     * a model's texture, so that it flows as fast and as finely, and in the own texture's layer, over the area as a texture of
     * its own, repeated.
     */
    private static void flowOver(IconArea area) {
        float x = area.width / 128F, y = area.height / 64F;
        if (layer == Layer.OWN) {
            bindTexture(area.texture.getGlTextureId());
            GL11.glMatrixMode(GL11.GL_TEXTURE);
            GL11.glLoadIdentity();
            GL11.glScalef(1 / x, 1 / y, 1); // Back in the area's own coordinates, as the area itself flows.
            GL11.glTranslatef(0.5F * x, 0.5F * y, 0);
            GL11.glMultMatrix(FLOW);
            GL11.glScalef(x, y, 1);
            GL11.glTranslatef(-0.5F, -0.5F, 0);
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
        } else flowOver(x, y, 0.5F, 0.5F);
        GL11.glMatrixMode(GL11.GL_TEXTURE);
        GL11.glScalef(1 / (area.maxU - area.minU), 1 / (area.maxV - area.minV), 1);
        GL11.glTranslatef(-area.minU, -area.minV, 0);
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
    }

    /** The atlas icon the face whose first texture coordinates are at [at] reads in its middle, [last] if it still does. */
    private static TextureAtlasSprite iconAt(TextureMap atlas, int[] data, int at, int size, int corners, TextureAtlasSprite last) {
        float u = 0, v = 0;
        for (int i = at; i < at + corners * size; i += size) {
            u += Float.intBitsToFloat(data[i]) / corners;
            v += Float.intBitsToFloat(data[i + 1]) / corners;
        }
        return iconAt(atlas, u, v, last);
    }

    /** The atlas icon at [u] and [v], [last] if it still is. */
    private static TextureAtlasSprite iconAt(TextureMap atlas, float u, float v, TextureAtlasSprite last) {
        if (last != null && covers(last, u, v)) return last;
        for (TextureAtlasSprite icon : ((GlintAtlasIcons) atlas).nin$icons().values()) if (covers(icon, u, v)) return icon;
        return null;
    }

    private static boolean covers(TextureAtlasSprite icon, float u, float v) {
        return icon.getMinU() <= u && u <= icon.getMaxU() && icon.getMinV() <= v && v <= icon.getMaxV();
    }

    private static TextureMap atlas(ResourceLocation location) {
        ITextureObject texture = Minecraft.getMinecraft().getTextureManager().getTexture(location);
        return texture instanceof TextureMap ? (TextureMap) texture : null;
    }

    /** The area of [icon] from pixel [x0], [y0] to [x1], [y1], made the first time. */
    private static IconArea area(TextureAtlasSprite icon, int x0, int y0, int x1, int y1) {
        return AREAS.computeIfAbsent(icon, key -> new HashMap<>()).computeIfAbsent((long) x0 | (long) y0 << 16 | (long) x1 << 32 | (long) y1 << 48, key -> new IconArea(icon, x0, y0, x1, y1));
    }

    /** The area of [icon] faces read within [bounds] of the atlas (widen), out to the pixels they touch; the whole icon if they read none. */
    private static IconArea area(TextureAtlasSprite icon, float[] bounds) {
        int width = icon.getIconWidth(), height = icon.getIconHeight();
        float spanU = icon.getMaxU() - icon.getMinU(), spanV = icon.getMaxV() - icon.getMinV();
        int x0 = Math.max(0, (int) Math.floor((bounds[0] - icon.getMinU()) / spanU * width + 1E-3)), y0 = Math.max(0, (int) Math.floor((bounds[1] - icon.getMinV()) / spanV * height + 1E-3)); // Texture coordinates lie on pixel edges.
        int x1 = Math.min(width, (int) Math.ceil((bounds[2] - icon.getMinU()) / spanU * width - 1E-3)), y1 = Math.min(height, (int) Math.ceil((bounds[3] - icon.getMinV()) / spanV * height - 1E-3));
        return x1 > x0 && y1 > y0 ? area(icon, x0, y0, x1, y1) : area(icon, 0, 0, width, height);
    }

    /** Widens [bounds] (minU, minV, maxU, maxV) by the texture coordinates of vertices [from] to [to], [size] ints each with them at [uv]. */
    private static void widen(float[] bounds, int[] data, int from, int to, int size, int uv) {
        for (int i = from * size + uv; i < to * size; i += size) {
            float u = Float.intBitsToFloat(data[i]), v = Float.intBitsToFloat(data[i + 1]);
            bounds[0] = Math.min(bounds[0], u);
            bounds[1] = Math.min(bounds[1], v);
            bounds[2] = Math.max(bounds[2], u);
            bounds[3] = Math.max(bounds[3], v);
        }
    }

    /**
     * A texture of the pixels flowed as an own texture, each color times its alpha and opaque: the glint adds the color
     * whatever the alpha, so transparent pixels, often white, would glint where nothing is drawn, and the blur fades to adding
     * nothing. With GlintMekanismOwnTextureGlint, also times the glint texture's, a quarter of it each way from its middle
     * stretched over them all, since the whole of it would make its pattern flow by far finer, as if faster. [blur] reads it
     * linearly as the glint texture is.
     */
    private static DynamicTexture ownTexture(int[] pixels, int width, int height, boolean blur) {
        BufferedImage glint = glinted ? readImage(GLINT) : null;
        int patternWidth = glint == null ? 0 : glint.getWidth() / 4, patternHeight = glint == null ? 0 : glint.getHeight() / 4;
        int[] pattern = glint == null ? null : glint.getRGB(glint.getWidth() * 3 / 8, glint.getHeight() * 3 / 8, patternWidth, patternHeight, null, 0, patternWidth);
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            int pixel = pixels[y * width + x], alpha = pixel >>> 24, over = pattern == null ? 0xFFFFFF : pattern[y * patternHeight / height * patternWidth + x * patternWidth / width];
            pixels[y * width + x] = 0xFF000000 | (pixel >> 16 & 255) * alpha / 255 * (over >> 16 & 255) / 255 << 16 | (pixel >> 8 & 255) * alpha / 255 * (over >> 8 & 255) / 255 << 8 | (pixel & 255) * alpha / 255 * (over & 255) / 255;
        }
        return upload(pixels, width, height, blur);
    }

    /** A texture of [pixels], read linearly with [blur]. What was bound stays bound. */
    private static DynamicTexture upload(int[] pixels, int width, int height, boolean blur) {
        int bound = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        DynamicTexture texture = new DynamicTexture(width, height);
        System.arraycopy(pixels, 0, texture.getTextureData(), 0, width * height);
        texture.updateDynamicTexture();
        if (blur) { // Uploading it left it bound.
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        }
        bindTexture(bound);
        return texture;
    }

    /** Makes the own textures again once GlintMekanismOwnTextureGlint changes. */
    private static void checkGlinted() {
        if (glinted == MekanismTweaks.glintMekanismOwnTextureGlint) return;
        glinted = MekanismTweaks.glintMekanismOwnTextureGlint;
        forget();
    }

    /** Lets go of the textures made, to make them again; also as resources reload, which makes the atlases and icons again. */
    private static void forget() {
        for (OwnTexture own : OWN_TEXTURES.values()) if (own.repeated != null) own.repeated.deleteGlTexture();
        for (Map<Long, IconArea> areas : AREAS.values())
            for (IconArea area : areas.values()) {
                area.texture.deleteGlTexture();
                if (area.squared != null) area.squared.deleteGlTexture();
            }
        OWN_TEXTURES.clear();
        AREAS.clear();
        ATLAS_IMAGES.clear();
    }

    /**
     * The pixels of [icon]'s first frame. An atlas may let go of an icon's own pixels once it is made (1.7.10 does unless the
     * icon is animated), so they are read back from the atlas, the model's texture when the icon is first drawn.
     */
    private static int[] iconPixels(TextureAtlasSprite icon) {
        int width = icon.getIconWidth(), height = icon.getIconHeight();
        if (icon.getFrameCount() > 0) return icon.getFrameTextureData(0)[0];
        int[] pixels = new int[width * height];
        TextureMap atlas = atlas(texture);
        if (atlas == null) return pixels;
        BufferedImage image = ATLAS_IMAGES.computeIfAbsent(atlas, GlintEffect::readAtlas);
        if (icon.getOriginX() + width > image.getWidth() || icon.getOriginY() + height > image.getHeight()) return pixels; // Not this atlas's.
        return image.getRGB(icon.getOriginX(), icon.getOriginY(), width, height, pixels, 0, width);
    }

    /** An atlas as its texture has it, read back from GL; its size is the texture's, which its icons' texture coordinates, drawn in by 0.01 pixels in 1.7.10, do not give. */
    private static BufferedImage readAtlas(TextureMap atlas) {
        int bound = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, atlas.getGlTextureId());
        int width = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH), height = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
        IntBuffer buffer = BufferUtils.createIntBuffer(width * height);
        GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, buffer); // As the ARGB ints of images.
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, bound);
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        buffer.get(((DataBufferInt) image.getRaster().getDataBuffer()).getData());
        return image;
    }

    private static BufferedImage readImage(ResourceLocation location) {
        try (InputStream in = Minecraft.getMinecraft().getResourceManager().getResource(location).getInputStream()) {
            return ImageIO.read(in);
        } catch (IOException e) {
            return null;
        }
    }

    /** Sends [count] vertices from [from] of what drawIcons has again, and draws them. */
    public interface Draw {
        void draw(int from, int count);
    }

    /**
     * A model's own texture as its glint flows it: only the area the parts of the models drawn with it lay out, repeated over
     * the whole. Flowing the rest, such as the light green filling most of the Free Runners' texture, would flow colors
     * nothing is drawn in.
     */
    private static class OwnTexture {

        private final ResourceLocation location;
        private final Set<ModelBase> models = new HashSet<>();
        private float minU = 1, minV = 1, maxU = 0, maxV = 0;
        private DynamicTexture repeated; // Null until it is read.

        private OwnTexture(ResourceLocation location) {
            this.location = location;
        }

        /** Widens the area by the model's parts, before any of them is drawn, and repeats it again if it grew. */
        private void cover(ModelBase model) {
            float left = minU, top = minV, right = maxU, bottom = maxV;
            for (ModelRenderer part : model.boxList)
                for (ModelBox box : part.cubeList)
                    for (TexturedQuad quad : ((GlintModelBox) box).nin$quadList())
                        for (PositionTextureVertex vertex : quad.vertexPositions) {
                            minU = Math.min(minU, vertex.texturePositionX);
                            minV = Math.min(minV, vertex.texturePositionY);
                            maxU = Math.max(maxU, vertex.texturePositionX);
                            maxV = Math.max(maxV, vertex.texturePositionY);
                        }
            if (minU == left && minV == top && maxU == right && maxV == bottom) return;

            BufferedImage image = readImage(location);
            if (image == null) return;
            int width = image.getWidth(), height = image.getHeight();
            int x0 = Math.max(0, (int) Math.floor(minU * width + 1E-3)), y0 = Math.max(0, (int) Math.floor(minV * height + 1E-3)); // Texture coordinates lie on pixel edges.
            int x1 = Math.min(width, (int) Math.ceil(maxU * width - 1E-3)), y1 = Math.min(height, (int) Math.ceil(maxV * height - 1E-3));
            if (repeated != null) repeated.deleteGlTexture();
            repeated = null;
            if (x1 <= x0 || y1 <= y0) return;

            int[] pixels = image.getRGB(0, 0, width, height, null, 0, width), area = new int[width * height];
            for (int y = 0; y < height; y++) for (int x = 0; x < width; x++)
                area[y * width + x] = pixels[(y0 + Math.floorMod(y - y0, y1 - y0)) * width + x0 + Math.floorMod(x - x0, x1 - x0)];
            repeated = ownTexture(area, width, height, false);
        }

    }

    /**
     * An area of an icon's first frame, as a texture of its own blurred as the glint texture is, and the texture coordinates of
     * its edges in the atlas. Only the area faces read flows, as an icon may hold more, such as the variants of a connected
     * texture.
     */
    private static class IconArea {

        private final DynamicTexture texture;
        private DynamicTexture squared; // Null until it is drawn.
        private final int[] pixels; // As the texture has them.
        private final int width, height;
        private final float minU, minV, maxU, maxV;

        private IconArea(TextureAtlasSprite icon, int x0, int y0, int x1, int y1) {
            int iconWidth = icon.getIconWidth(), iconHeight = icon.getIconHeight();
            width = x1 - x0;
            height = y1 - y0;
            int[] frame = iconPixels(icon);
            pixels = new int[width * height];
            for (int y = 0; y < height; y++) System.arraycopy(frame, (y0 + y) * iconWidth + x0, pixels, y * width, width);
            texture = ownTexture(pixels, width, height, true);
            float spanU = icon.getMaxU() - icon.getMinU(), spanV = icon.getMaxV() - icon.getMinV();
            minU = icon.getMinU() + spanU * x0 / iconWidth;
            minV = icon.getMinV() + spanV * y0 / iconHeight;
            maxU = icon.getMinU() + spanU * x1 / iconWidth;
            maxV = icon.getMinV() + spanV * y1 / iconHeight;
        }

        /** The texture with each color squared, made the first time (startIcon). */
        private DynamicTexture squared() {
            if (squared != null) return squared;
            int[] square = new int[width * height];
            for (int i = 0; i < square.length; i++) {
                int pixel = pixels[i], red = pixel >> 16 & 255, green = pixel >> 8 & 255, blue = pixel & 255;
                square[i] = 0xFF000000 | red * red / 255 << 16 | green * green / 255 << 8 | blue * blue / 255;
            }
            return squared = upload(square, width, height, true);
        }

    }

}
