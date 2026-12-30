package dev.felnull.mekanismtweaks.bundle;

import cpw.mods.fml.client.IModGuiFactory;
import cpw.mods.fml.common.FMLLog;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLEvent;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLLoadCompleteEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerAboutToStartEvent;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import cpw.mods.fml.common.event.FMLServerStoppedEvent;
import cpw.mods.fml.common.event.FMLServerStoppingEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The mod of a jar made by bundle.py, which takes @Mod off each variant's MekanismTweaks: hands FML's events and the config screen to the variant for the installed Mekanism.
 */
@Mod(modid = "mekanismtweaks", dependencies = "required-after:unimixins;required-before:Mekanism", guiFactory = "dev.felnull.mekanismtweaks.bundle.Bundle$GuiFactory")
public class Bundle {

    private static final String VARIANT = select(); // Its package (dev.felnull.mekanismtweaks.v9), or null without Mekanism.

    private final Object mod;

    public Bundle() throws ReflectiveOperationException {
        mod = VARIANT == null ? null : Class.forName(VARIANT + ".MekanismTweaks").newInstance();
        if (mod == null) return;

        Set<Class<?>> handed = new HashSet<>();
        for (Method method : Bundle.class.getMethods()) if (method.isAnnotationPresent(Mod.EventHandler.class)) handed.add(method.getParameterTypes()[0]);
        for (Method method : mod.getClass().getMethods())
            if (method.isAnnotationPresent(Mod.EventHandler.class) && !handed.contains(method.getParameterTypes()[0]))
                throw new IllegalStateException("The bundle does not hand " + method.getParameterTypes()[0].getSimpleName() + " to " + method);
    }

    /** The variant whose Variant.selected is true, as each decides for its mixins: none only without Mekanism. */
    private static String select() {
        List<String> variants = new ArrayList<>();
        try (InputStream list = Bundle.class.getClassLoader().getResourceAsStream("META-INF/mekanismtweaks/variants.txt");
             BufferedReader reader = new BufferedReader(new InputStreamReader(list, StandardCharsets.UTF_8))) {
            for (String line; (line = reader.readLine()) != null; ) variants.add("dev.felnull.mekanismtweaks." + line.split("\t")[0]);
            for (String variant : variants) {
                if (!Class.forName(variant + ".Variant").getField("selected").getBoolean(null)) continue;
                FMLLog.info("MekanismTweaks loads %s for %s", variant, Class.forName(variant + ".ModPresence").getMethod("mekanism").invoke(null));
                return variant;
            }
        } catch (Exception e) {
            throw e instanceof RuntimeException ? (RuntimeException) e : new IllegalStateException(e);
        }
        FMLLog.warning("Mekanism is not installed, so MekanismTweaks does nothing.");
        return null;
    }

    private void hand(FMLEvent event) {
        if (mod == null) return;
        for (Method method : mod.getClass().getMethods()) {
            if (!method.isAnnotationPresent(Mod.EventHandler.class) || method.getParameterTypes()[0] != event.getClass()) continue;
            try {
                method.invoke(mod, event);
            } catch (InvocationTargetException e) {
                throw e.getCause() instanceof RuntimeException ? (RuntimeException) e.getCause() : new IllegalStateException(e.getCause());
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        hand(event);
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        hand(event);
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        hand(event);
    }

    @Mod.EventHandler
    public void loadComplete(FMLLoadCompleteEvent event) {
        hand(event);
    }

    @Mod.EventHandler
    public void serverAboutToStart(FMLServerAboutToStartEvent event) {
        hand(event);
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        hand(event);
    }

    @Mod.EventHandler
    public void serverStarted(FMLServerStartedEvent event) {
        hand(event);
    }

    @Mod.EventHandler
    public void serverStopping(FMLServerStoppingEvent event) {
        hand(event);
    }

    @Mod.EventHandler
    public void serverStopped(FMLServerStoppedEvent event) {
        hand(event);
    }

    /** The variant's ConfigGuiFactory. */
    public static class GuiFactory implements IModGuiFactory {

        private IModGuiFactory variant;

        @Override
        public void initialize(Minecraft minecraftInstance) {
            if (VARIANT == null) return;
            try {
                variant = (IModGuiFactory) Class.forName(VARIANT + ".ConfigGuiFactory").newInstance();
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            variant.initialize(minecraftInstance);
        }

        @Override
        public Class<? extends GuiScreen> mainConfigGuiClass() {
            return variant == null ? null : variant.mainConfigGuiClass();
        }

        @Override
        public Set<RuntimeOptionCategoryElement> runtimeGuiCategories() {
            return variant == null ? null : variant.runtimeGuiCategories();
        }

        @Override
        public RuntimeOptionGuiHandler getHandlerFor(RuntimeOptionCategoryElement element) {
            return variant == null ? null : variant.getHandlerFor(element);
        }

    }

}
