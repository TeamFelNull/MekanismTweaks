package dev.felnull.mekanismtweaks.module;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.common.Mekanism;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IResourcePack;
import net.minecraft.client.resources.data.IMetadataSection;
import net.minecraft.client.resources.data.MetadataSerializer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.annotation.Nullable;
import java.awt.image.BufferedImage;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Mekanism's images redrawn by MekanismTweaks, as the radial menus' icons and the Configurator's, wherever Mekanism draws them, and the icons of the modes
 * MekanismTweaks adds beside them. Served after the mods' own resources and before the resource packs, which may redraw them again.
 */
@SideOnly(Side.CLIENT)
public class MekanismTextureTweaks implements IResourcePack {

    private static final String ROOT = "/assets/mekanismtweaks/override/";

    /** Before the first reload of the resources, which takes Minecraft's default packs, the mods', then the resource packs. */
    public static void register() {
        List<IResourcePack> packs = ObfuscationReflectionHelper.getPrivateValue(Minecraft.class, Minecraft.getMinecraft(), "field_110449_ao");
        packs.add(new MekanismTextureTweaks());
    }

    public static void refresh() {
        Minecraft.getMinecraft().scheduleResourcesRefresh();
    }

    private static String path(ResourceLocation location) {
        return ROOT + location.getNamespace() + "/" + location.getPath();
    }

    @Override
    public InputStream getInputStream(ResourceLocation location) throws FileNotFoundException {
        InputStream stream = redraws(location) ? MekanismTextureTweaks.class.getResourceAsStream(path(location))
                : Mekanism.class.getResourceAsStream(originalIcon(location));
        if (stream == null) throw new FileNotFoundException(location.toString());
        return stream;
    }

    @Override
    public boolean resourceExists(ResourceLocation location) {
        if (MekanismTextureTweaks.class.getResource(path(location)) == null) return false;
        return redraws(location) || Mekanism.class.getResource("/assets/mekanism/" + location.getPath()) == null;
    }

    private static boolean redraws(ResourceLocation location) {
        return location.getPath().equals("gui/slot/overlay_select.png") ? MekanismTweaks.moduleTweakerTweaks : MekanismTweaks.radialMenuTweaks;
    }

    private static String originalIcon(ResourceLocation location) {
        String icon = location.getPath();
        if (icon.startsWith("gui/radial/blasting_")) return "/assets/mekanism/gui/radial/blasting_extreme.png";
        if (icon.startsWith("gui/radial/speed_")) return "/assets/mekanism/gui/radial/speed_extreme.png";
        return "/assets/mekanism/gui/radial/speed_off.png";
    }

    @Override
    public Set<String> getResourceDomains() {
        return Collections.singleton("mekanism");
    }

    @Nullable
    @Override
    public <T extends IMetadataSection> T getPackMetadata(MetadataSerializer serializer, String section) {
        return null;
    }

    @Override
    public BufferedImage getPackImage() throws FileNotFoundException {
        throw new FileNotFoundException("pack.png");
    }

    @Override
    public String getPackName() {
        return "MekanismTweaks";
    }

}
