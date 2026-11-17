package dev.felnull.mekanismtweaks;

import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;
import zone.rong.mixinbooter.service.ModDiscoverer;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Decides which mixins to apply. Apart from the coremod class, as FML loads that before Mixin is on the classpath.
 */
public class MixinPlugin implements IMixinConfigPlugin {

    private static final String MIXIN_PACKAGE = "dev.felnull.mekanismtweaks.mixin.";
    private static final String REQUIRES_MOD = Type.getDescriptor(RequiresMod.class);
    private static final Map<String, String> requiredMods = new HashMap<>();

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        for (String name = mixinClassName; name.length() > MIXIN_PACKAGE.length(); name = name.substring(0, name.lastIndexOf('.'))) {
            String mod = requiredMod(name.equals(mixinClassName) ? name : name + ".package-info"); // The mixin itself, then its packages.
            if (mod != null && !ModDiscoverer.isModPresent(mod)) return false;
        }
        String mixin = mixinClassName.substring(MIXIN_PACKAGE.length());
        if (mixin.startsWith("upgrade.")) return MekanismTweaks.enableExtendedUpgrade;
        if (mixin.startsWith("enchant.")) return MekanismTweaks.enableMekanismEnchant;
        return true;
    }

    // Reads the bytecode, so the class is not loaded.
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

    @Override
    public String getRefMapperConfig() {
        return null;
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
    }

}
