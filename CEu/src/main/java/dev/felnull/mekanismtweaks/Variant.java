package dev.felnull.mekanismtweaks;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/**
 * Whether this is the variant for the installed Mekanism. A jar made by bundle.py holds each variant under its own package (dev.felnull.mekanismtweaks.v9),
 * and lists them in order in META-INF/mekanismtweaks/variants.txt, with a pattern for Mekanism's name and version; the first match is the one, and the last, with an empty
 * pattern, is the fallback. Without Mekanism, none is. Elsewhere, this is the only one.
 */
public final class Variant {

    public static final boolean selected = select();

    private Variant() {
    }

    private static boolean select() {
        InputStream list = Variant.class.getClassLoader().getResourceAsStream("META-INF/mekanismtweaks/variants.txt");
        if (list == null) return true;

        String own = Variant.class.getName().substring(0, Variant.class.getName().lastIndexOf('.'));
        own = own.substring(own.lastIndexOf('.') + 1); // From the class's name, as bundle.py moves the package names in strings too.
        String mekanism = ModPresence.mekanism();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(list, StandardCharsets.UTF_8))) {
            for (String line; mekanism != null && (line = reader.readLine()) != null; ) {
                String[] variant = line.split("\t", -1); // The last, empty pattern of the fallback included.
                if (Pattern.compile(variant[1]).matcher(mekanism).find()) return variant[0].equals(own);
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return false;
    }

}
