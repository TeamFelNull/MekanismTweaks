package mixinaudit;

import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLLoadCompleteEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.extensibility.IMixinConfig;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Mod(modid = "mixinaudit")
public class MixinAudit {

    private static final Logger LOGGER = LogManager.getLogger("MixinAudit");

    @Mod.EventHandler
    public void loadComplete(FMLLoadCompleteEvent event) {
        try {
            skipDeclinedTargets();
            MixinEnvironment.getCurrentEnvironment().audit();
            LOGGER.info("Mixin audit finished");
        } catch (Throwable t) {
            LOGGER.error("Mixin audit failed", t);
        }
        FMLCommonHandler.instance().exitJava(0, false);
    }

    /** Mixin keeps a target as unhandled when the config plugin declines every mixin of it, so the audit would force-load it and report it already loaded. */
    @SuppressWarnings("unchecked")
    private static void skipDeclinedTargets() throws ReflectiveOperationException {
        Object processor = field(MixinEnvironment.getCurrentEnvironment().getActiveTransformer(), "processor");
        for (Object config : (List<Object>) field(processor, "configs")) {
            Set<String> unhandled = (Set<String>) field(config, "unhandledTargets");
            Map<String, List<Object>> mixins = (Map<String, List<Object>>) field(config, "mixinMapping");
            List<String> declined = new ArrayList<>();
            for (String target : unhandled) if (mixins.containsKey(target) && noneApplies(mixins.get(target), target)) declined.add(target);
            unhandled.removeAll(declined);
            if (!declined.isEmpty()) LOGGER.info("Skipping {} targets whose every mixin {} declined: {}", declined.size(), ((IMixinConfig) config).getName(), declined);
        }
    }

    private static boolean noneApplies(List<Object> mixins, String target) throws ReflectiveOperationException {
        for (Object mixin : mixins) {
            Method shouldApply = mixin.getClass().getMethod("shouldApplyMixin", String.class); // MixinInfo is package-private.
            shouldApply.setAccessible(true);
            if ((boolean) shouldApply.invoke(mixin, target)) return false;
        }
        return true;
    }

    private static Object field(Object owner, String name) throws ReflectiveOperationException {
        for (Class<?> c = owner.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Field field = c.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(owner);
            } catch (NoSuchFieldException ignored) {
            }
        }
        throw new NoSuchFieldException(name);
    }

}
