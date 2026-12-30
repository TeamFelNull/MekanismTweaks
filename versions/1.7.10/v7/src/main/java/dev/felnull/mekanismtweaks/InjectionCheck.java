package dev.felnull.mekanismtweaks;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.spongepowered.asm.lib.ClassReader;
import org.spongepowered.asm.lib.tree.AbstractInsnNode;
import org.spongepowered.asm.lib.tree.AnnotationNode;
import org.spongepowered.asm.lib.tree.ClassNode;
import org.spongepowered.asm.lib.tree.MethodInsnNode;
import org.spongepowered.asm.lib.tree.MethodNode;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.transformer.ext.Extensions;
import org.spongepowered.asm.mixin.transformer.ext.IExtension;
import org.spongepowered.asm.mixin.transformer.ext.ITargetClassContext;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Logs the handlers that went in nowhere, as Mixin is silent about those the configs do not require. Mixin itself logs a mixin it cannot apply at all.
 */
public class InjectionCheck implements IExtension {

    private static final Logger LOGGER = LogManager.getLogger("MekanismTweaks");
    private static final Map<String, Set<String>> handlers = new ConcurrentHashMap<>(); // Target class -> its mixin#handler.
    private static boolean registered;

    static synchronized void register() {
        if (registered) return;
        registered = true;
        Extensions extensions = (Extensions) ((IMixinTransformer) MixinEnvironment.getCurrentEnvironment().getActiveTransformer()).getExtensions();
        extensions.add(new InjectionCheck());
        extensions.select(MixinEnvironment.getCurrentEnvironment()); // MixinBooter has selected them before the configs load.
    }

    static void applied(ClassNode target, IMixinInfo mixin) {
        for (MethodNode method : mixin.getClassNode(ClassReader.SKIP_CODE).methods)
            if (isInjector(method)) handlers.computeIfAbsent(target.name, name -> new HashSet<>()).add(mixin.getClassName() + "#" + method.name);
    }

    private static boolean isInjector(MethodNode method) {
        if (method.visibleAnnotations != null) for (AnnotationNode annotation : method.visibleAnnotations)
            if ((annotation.desc.startsWith("Lorg/spongepowered/asm/mixin/injection/") || annotation.desc.startsWith("Lcom/llamalad7/mixinextras/injector/"))
                    && annotation.values != null && annotation.values.contains("method")) return true;
        return false;
    }

    /** The last of a class's transformation, after MixinExtras has put in the wrapping injectors. */
    @Override
    public void export(MixinEnvironment env, String name, boolean force, ClassNode classNode) {
        Set<String> expected = handlers.remove(classNode.name);
        if (expected == null) return;

        Map<String, String> merged = new HashMap<>(); // The name in the target -> mixin#handler.
        for (MethodNode method : classNode.methods)
            if (method.visibleAnnotations != null) for (AnnotationNode annotation : method.visibleAnnotations)
                if (annotation.desc.equals("Lorg/spongepowered/asm/mixin/transformer/meta/MixinMerged;"))
                    merged.put(method.name, annotation.values.get(annotation.values.indexOf("mixin") + 1) + "#" + method.name.substring(method.name.lastIndexOf('$') + 1));

        Set<String> called = new HashSet<>();
        for (MethodNode method : classNode.methods)
            for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext())
                if (insn instanceof MethodInsnNode && ((MethodInsnNode) insn).owner.equals(classNode.name)) called.add(merged.get(((MethodInsnNode) insn).name));

        for (String handler : expected)
            if (!called.contains(handler)) LOGGER.error("{} went in nowhere in {}, so what it does is missing. The mod it changes may be of another version.", handler, name);
    }

    @Override
    public boolean checkActive(MixinEnvironment environment) {
        return true;
    }

    @Override
    public void preApply(ITargetClassContext context) {
    }

    @Override
    public void postApply(ITargetClassContext context) {
    }

}
