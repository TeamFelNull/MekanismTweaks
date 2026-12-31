plugins {
    id("com.gtnewhorizons.gtnhconvention")
}

// The sources in src/main/java are composed from the common ones and the patch groups (../../../common, ../../../patches), not written here.
version = "1.7.10-CE-dev"
extra["modVersion"] = version

// All the errors, as porting goes through them all.
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.addAll(listOf("-Xmaxerrs", "10000"))
}

// Names for what MCP 12 leaves unnamed, from newer MCPs.
apply(from = "../../../mappings/layered.gradle")

// mcmod.info, expanded with the mod's own properties.
apply(from = "../../../mod.gradle")

// Mekanism's source for reading (the commit this version is built against), unpacked into build/rfg/mekanism-src.
extra["mekanismSourceRevision"] = "78ad7b99d68ee61396892c076f955e00f48aaa0d" // 9.10.53
extra["mekanismSourceRepository"] = "Thorfusion/Mekanism-Community-Edition"
apply(from = "mekanism-source.gradle")
apply(from = "../../../compose.gradle")

// MixinBooterLegacy registers these after Forge has added mod jars to the classloader.
tasks.named<Jar>("jar") {
    manifest.attributes.remove("MixinConfigs")
}
tasks.named("generateAssets") {
    enabled = false
}

// The language files as 1.7.10 reads them, with the country in capitals (en_US.lang); the common ones are 1.12.2's
// (en_us.lang). Renamed here, not in the sources, as Windows and Git take the two for the same file.
tasks.processResources {
    filesMatching("assets/mekanismtweaks/lang/*.lang") {
        name = name.replace(Regex("_([a-z]+)\\.lang$")) { "_${it.groupValues[1].uppercase()}.lang" }
    }
}
