package dev.felnull.mekanismtweaks;

import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * The glint on items and worn equipment, for whatever makes an item glint, not only enchantments.
 */
@SideOnly(Side.CLIENT)
public class GlintEffect {

    public static final ResourceLocation GLINT = new ResourceLocation("textures/misc/enchanted_item_glint.png");
    public static boolean renderingGlint; // Only the client's render thread uses it.

}
