package dev.rlcraft.ice.hooks;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.DataInputStream;
import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Does not initialize foreign classes while LaunchWrapper is still discovering coremods. */
final class ExternalTerrainRendererDiscovery {
    private static final String NOTHIRIUM_PLUGIN = "meldexun.nothirium.mc.asm.NothiriumPlugin";
    private static final String NOTHIRIUM_RENDERER = "meldexun/nothirium/mc/renderer/ChunkRenderManager.class";
    private static final String CELERITAS_PLUGIN = "org.taumc.celeritas.core.CeleritasLoadingPlugin";
    private static final String THALLIUM_FIXES = "me.landon9999.thalliumfixes.core.FixesLoadingPlugin";
    private static final String SAVE_MIXINS = "me/landon9999/thalliumfixes/mixin/server/save/";
    private static final String CELERITAS_RENDERER =
        "org/taumc/celeritas/impl/render/terrain/CeleritasWorldRenderer.class";
    private static final String CELERITAS_ROOT = "org/taumc/celeritas/";
    private static final String MIXIN_PACKAGE = "org.taumc.celeritas.mixin";
    private static final String MIXIN_PLUGIN = MIXIN_PACKAGE + ".CeleritasVintageMixinPlugin";
    private static final Pattern DISPLAY_NAME = Pattern.compile("\"name\"\\s*:\\s*\"(Voxtavium|Celeritas)\"");
    private final List<String> matches = new ArrayList<>();
    private boolean celeritas;
    private boolean srpModelBatching;
    private boolean thalliumFixes;

    private ExternalTerrainRendererDiscovery() { }

    static boolean present(File game) {
        return scan(game).size() != 0;
    }

    static ExternalTerrainRendererDiscovery scan(File game) {
        ExternalTerrainRendererDiscovery result = new ExternalTerrainRendererDiscovery();
        File mods = new File(game, "mods");
        result.scanDirectory(mods);
        result.scanDirectory(new File(mods, "1.12.2"));
        Collections.sort(result.matches);
        return result;
    }

    int size() { return matches.size(); }
    boolean hasCeleritas() { return celeritas; }
    boolean hasSrpModelBatching() { return srpModelBatching; }
    boolean hasThalliumFixes() { return thalliumFixes; }
    @Override public String toString() { return String.join(", ", matches); }

    private void scanDirectory(File directory) {
        File[] files = directory.listFiles();
        if (files == null) return;
        for (File file : files) {
            if (!file.isFile() || !file.getName().endsWith(".jar")) continue;
            try (JarFile jar = new JarFile(file, false)) {
                Manifest manifest = jar.getManifest();
                if (manifest == null) continue;
                Attributes attributes = manifest.getMainAttributes();
                String plugin = attributes.getValue("FMLCorePlugin");
                // The bundled save plugin is separate from the renderer. Never count it as one.
                if (THALLIUM_FIXES.equals(plugin)
                    && complete(jar, plugin, SAVE_MIXINS + "MinecraftServerMixin.class")
                    && jar.getJarEntry(SAVE_MIXINS + "AnvilChunkLoaderMixin.class") != null
                    && jar.getJarEntry("mixins.thalliumfixes.server.json") != null) {
                    thalliumFixes = true;
                    continue;
                }
                String name;
                if (NOTHIRIUM_PLUGIN.equals(plugin) && complete(jar, plugin, NOTHIRIUM_RENDERER)) {
                    name = "Nothirium";
                } else if (CELERITAS_PLUGIN.equals(plugin) && complete(jar, plugin, CELERITAS_RENDERER)) {
                    celeritas = true;
                    srpModelBatching |= providesSrpModelBatching(jar);
                    name = celeritasName(jar, attributes);
                } else continue;
                matches.add(name + " (" + directory.getName() + "/" + file.getName() + ")");
            } catch (IOException ignored) {
                // Forge owns diagnostics for an unreadable mod. A filename is not proof of ownership.
            }
        }
    }

    private static boolean complete(JarFile jar, String plugin, String renderer) {
        return jar.getJarEntry(plugin.replace('.', '/') + ".class") != null && jar.getJarEntry(renderer) != null;
    }

    private static boolean providesSrpModelBatching(JarFile jar) {
        if (jar.getJarEntry(CELERITAS_ROOT + "impl/render/model/SrpModelRegistry.class") == null) return false;
        boolean normal = jar.getJarEntry(CELERITAS_ROOT + "impl/render/model/SrpGpuBatch.class") != null
            && jar.getJarEntry(CELERITAS_ROOT + "mixin/core/render/SrpModelRendererMixin.class") != null;
        boolean shaders = jar.getJarEntry(CELERITAS_ROOT + "impl/shaders/SrpShaderBatch.class") != null
            && jar.getJarEntry(CELERITAS_ROOT + "mixin/shaders/compat/SrpShaderModelRendererMixin.class") != null;
        if (!(normal || shaders) || jar.getJarEntry(MIXIN_PLUGIN.replace('.', '/') + ".class") == null) return false;

        // Voxtavium 1.3 leaves "client" empty. Its plugin discovers mixins by scanning this package.
        String config = metadata(jar, "mixins.celeritas.json");
        if (config == null) return false;
        try (JsonReader reader = new JsonReader(new StringReader(config))) {
            reader.beginObject();
            boolean plugin = false;
            boolean mixinPackage = false;
            while (reader.hasNext()) {
                String key = reader.nextName();
                if ("plugin".equals(key)) plugin = MIXIN_PLUGIN.equals(reader.nextString());
                else if ("package".equals(key)) mixinPackage = MIXIN_PACKAGE.equals(reader.nextString());
                else reader.skipValue();
            }
            reader.endObject();
            return plugin && mixinPackage && reader.peek() == JsonToken.END_DOCUMENT;
        } catch (IOException | IllegalStateException | NumberFormatException ignored) {
            // A malformed optional model configuration must not affect terrain ownership.
            return false;
        }
    }

    // Both mods use modid "celeritas". Optional branding affects the log only.
    private static String celeritasName(JarFile jar, Attributes attributes) {
        if (attributes.getValue("Voxtavium-Git-Revision") != null) return "Voxtavium";
        String info = metadata(jar, "mcmod.info");
        if (info != null) {
            Matcher name = DISPLAY_NAME.matcher(info);
            if (name.find()) return name.group(1);
        }
        return "Celeritas 系渲染器";
    }

    private static String metadata(JarFile jar, String path) {
        JarEntry info = jar.getJarEntry(path);
        if (info != null && info.getSize() > 0 && info.getSize() <= 65536) {
            try (DataInputStream input = new DataInputStream(jar.getInputStream(info))) {
                byte[] bytes = new byte[(int) info.getSize()];
                input.readFully(bytes);
                return new String(bytes, StandardCharsets.UTF_8);
            } catch (IOException ignored) {
                // Unreadable metadata must not reactivate ICE's renderer.
            }
        }
        return null;
    }
}
