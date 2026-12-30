package dev.felnull.mekanismtweaks;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The mod a mixin, or every mixin in a package (package-info), needs. Without it, {@link MixinPlugin} does not apply them.
 */
@Retention(RetentionPolicy.CLASS)
@Target({ElementType.TYPE, ElementType.PACKAGE})
public @interface RequiresMod {

    String value();

}
