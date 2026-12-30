package dev.felnull.mekanismtweaks;

import org.spongepowered.asm.lib.Type;
import org.spongepowered.asm.lib.tree.AnnotationNode;
import org.spongepowered.asm.lib.tree.ClassNode;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Decides which mixins to apply. Apart from the coremod class, as FML loads that before Mixin is on the classpath.
 */
public class MixinPlugin implements IMixinConfigPlugin {

    private static final String REQUIRES_MOD = Type.getDescriptor(RequiresMod.class);
    private static final String REFMAP = "mixins.mekanismtweaks.refmap.json"; // GTNHGradle names it so.
    private static final Map<String, String> requiredMods = new HashMap<>();

    public static final boolean cofh = ModPresence.exists("cofhcore");
    public static final boolean etfuturum = ModPresence.exists("etfuturum");
    public static final boolean generators = ModPresence.exists("mekanismgenerators");
    public static final boolean modules = ModPresence.exists("mekanismmekasuit"); // CE's modules came with MekaSuit, from 9.12.17 (1.7.10: 9.10.52).
    public static final boolean nuclear = ModPresence.exists("mekanismnuclear");
    public static final boolean tools = ModPresence.exists("mekanismtools");
    public static final boolean ultimate = ModPresence.exists("mekanismultimate");

    private String mixinPackage; // Its config's: each category has a config (upgrade.mixin), and each config a plugin.

    @Override
    public void onLoad(String mixinPackage) {
        this.mixinPackage = mixinPackage.endsWith(".") ? mixinPackage : mixinPackage + ".";
        InjectionCheck.register();
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (!Variant.selected) return false;
        for (String name = mixinClassName; name.length() > mixinPackage.length(); name = name.substring(0, name.lastIndexOf('.'))) {
            String mod = requiredMod(name.equals(mixinClassName) ? name : name + ".package-info"); // The mixin itself, then its packages.
            if (mod != null && !ModPresence.exists(mod)) return false;
        }
        if (mixinPackage.endsWith(".upgrade.mixin.")) return MekanismTweaks.enableExtendedUpgrade;
        if (mixinPackage.endsWith(".module.mixin.")) return MekanismTweaks.enableExtendedModule;
        if (mixinPackage.endsWith(".enchant.mixin.")) return MekanismTweaks.enableMekanismEnchant;
        if (mixinPackage.endsWith(".misc.mixin.")) return MekanismTweaks.enableMiscFeatures
                && (!mixinClassName.endsWith("Profile") || DiagnosticLog.PROFILE);
        if (mixinPackage.endsWith(".render.mixin.")) return MekanismTweaks.enableRenderTweaks;
        return true;
    }

    /** Reads the bytecode, so the class is not loaded. */
    private static String requiredMod(String className) {
        if (requiredMods.containsKey(className)) return requiredMods.get(className);
        String mod = null;
        try {
            ClassNode node = MixinService.getService().getBytecodeProvider().getClassNode(className);
            if (node.invisibleAnnotations != null)
                for (AnnotationNode annotation : node.invisibleAnnotations)
                    if (annotation.desc.equals(REQUIRES_MOD)) mod = (String) annotation.values.get(1);
        } catch (ClassNotFoundException e) {
            // A package without package-info.
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        requiredMods.put(className, mod);
        return mod;
    }

    /** None where Mixin would rewrite it to the development names (1.7.10's development client), as the annotations are in them already and the rewriting drops quantifiers ("<init>*" becomes "<init>"). */
    @Override
    public String getRefMapperConfig() {
        return MixinEnvironment.getCurrentEnvironment().getOption(MixinEnvironment.Option.REFMAP_REMAP) ? "none" : REFMAP;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        InjectionCheck.applied(targetClass, mixinInfo);
    }

}
