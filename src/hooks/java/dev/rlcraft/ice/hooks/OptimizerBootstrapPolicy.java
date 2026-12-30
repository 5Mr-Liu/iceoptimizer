package dev.rlcraft.ice.hooks;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.Reader;
import dev.rlcraft.ice.early.EarlyRendererOwnership;
import dev.rlcraft.ice.early.EarlySaveOwnership;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.apache.logging.log4j.LogManager;

/** Cold-start decisions only; never loads Forge configuration or the client runtime. */
final class OptimizerBootstrapPolicy {
    private static volatile boolean rendererEnabled = true;

    private OptimizerBootstrapPolicy() { }

    static void initialize(Map<String, Object> data) {
        rendererEnabled = true;
        EarlyRendererOwnership.initialize(false);
        EarlySaveOwnership.initialize(false);
        Object location = data == null ? null : data.get("mcLocation");
        if (!(location instanceof File)) return;
        ExternalTerrainRendererDiscovery renderers = ExternalTerrainRendererDiscovery.scan((File) location);
        if (renderers.hasThalliumFixes()) {
            EarlySaveOwnership.initialize(true);
            LogManager.getLogger("ICE Optimizer").info(
                "检测到 ThalliumFixes 存档补丁，跳过 ICE 自动保存分片和区块压缩队列，保留计划刻兼容修复和保存失败告警。");
        }
        if (renderers.size() > 0) {
            EarlyRendererOwnership.initializeExternal(renderers.hasCeleritas(), renderers.hasSrpModelBatching());
            rendererEnabled = false;
            LogManager.getLogger("ICE Optimizer").info(
                "检测到 {}，已停用 ICE 地形渲染和混合渲染层。Rustic 和 OTG 优化仍按原配置运行。", renderers);
            if (renderers.hasCeleritas()) {
                LogManager.getLogger("ICE Optimizer").info(
                    "外部渲染器下没有 ICE 模型和动画纹理作用域，跳过 lycanites-obj-render 和 vanilla-texture-parameters，保留独立 FoamFix 上传适配。");
                LogManager.getLogger("ICE Optimizer").info(renderers.hasSrpModelBatching()
                    ? "检测到外部 SRP 模型合批，跳过 srp-static-mesh，保留 srp-pose-cache 原配置。"
                    : "未检测到外部 SRP 模型合批，srp-static-mesh 按原配置运行。");
            }
            if (renderers.size() > 1) {
                LogManager.getLogger("ICE Optimizer").warn(
                    "安装了多个地形渲染器，请仅保留一个。ICE 不会调整这些模组的加载顺序。");
            }
            return;
        }
        File config = new File(new File((File) location, "config"), "ice-optimizer.cfg");
        if (!config.exists()) {
            selectNativeRenderer();
            return;
        }
        if (!config.isFile() || config.length() > 1024 * 1024) return;
        try (BufferedReader reader = Files.newBufferedReader(config.toPath(), StandardCharsets.UTF_8)) {
            rendererEnabled = readRendererEnabled(reader);
            if (!rendererEnabled) {
                LogManager.getLogger("ICE Optimizer").info(
                    "ICE 渲染层已在启动配置中关闭；不安装渲染层专用字节码钩子（修改此设置需要重启）");
            }
        } catch (IOException error) {
            LogManager.getLogger("ICE Optimizer").warn("无法读取启动配置；保留默认优化适配器", error);
        }
        boolean optimizerEnabled = true;
        try (BufferedReader reader = Files.newBufferedReader(config.toPath(), StandardCharsets.UTF_8)) {
            optimizerEnabled = readBoolean(reader, "enabled", true);
        } catch (IOException error) {
            LogManager.getLogger("ICE Optimizer").warn("无法读取优化器启用设置", error);
        }
        try (BufferedReader reader = Files.newBufferedReader(config.toPath(), StandardCharsets.UTF_8)) {
            if (optimizerEnabled && readBoolean(reader, "nativeTerrainRenderer", true))
                selectNativeRenderer();
        } catch (IOException error) {
            LogManager.getLogger("ICE Optimizer").warn("无法读取自有地形后端设置；保留既有路径", error);
        }
    }

    private static void selectNativeRenderer() {
        EarlyRendererOwnership.initialize(false, true);
        rendererEnabled = false;
        LogManager.getLogger("ICE Optimizer").info(
            "ICE 自有地形渲染器已选择；旧混合渲染层停用，区块构建和独立优化保留");
    }

    static boolean shouldInstall(TargetSpec target) {
        if (EarlySaveOwnership.hasThalliumFixes() && target.adapterId.equals("minecraft-autosave-slices")
            && !target.className.equals("net.minecraft.world.gen.ChunkProviderServer")) return false;
        if (target.adapterId.equals("framebuffer-reuse")) {
            String mode = System.getProperty("ice.framebufferReuse");
            return "on".equals(mode) || "observe".equals(mode);
        }
        if (EarlyRendererOwnership.hasNativeTerrainRenderer() && Boolean.getBoolean("ice.atlasBatch")
            && target.adapterId.equals("modern-animation-texture-map")) return true;
        if (target.adapterId.equals("native-terrain-vbo-selection"))
            return EarlyRendererOwnership.hasNativeTerrainRenderer();
        if (EarlyRendererOwnership.hasNativeTerrainRenderer()
            && (target.adapterId.equals("modern-terrain-upload-context")
                || target.adapterId.equals("modern-terrain-container-access")
                || target.adapterId.equals("modern-terrain-vbo-emitter")
                || target.adapterId.startsWith("modern-visibility-"))) return true;
        return shouldInstall(target, rendererEnabled);
    }

    static boolean shouldInstall(TargetSpec target, boolean enabled) {
        // The parameter scopes come from ICE's animation hooks. FoamFix's independent PBO hook
        // shares their module ID and must still be installed when those scopes are unavailable.
        if (EarlyRendererOwnership.hasCeleritas() && "vanilla-texture-parameters".equals(target.adapterId))
            return false;
        if (target.moduleIds.isEmpty()) return true;
        // Shared or unknown capabilities must retain their original installation path.
        for (String module : target.moduleIds) {
            if (!EarlyRendererOwnership.skipsClientModule(module)
                && (enabled || !EarlyRendererOwnership.isRendererModule(module))) return true;
        }
        return false;
    }

    /** Accept only an unambiguous boolean at general.settings.modernRenderer. */
    static boolean readRendererEnabled(Reader input) throws IOException {
        return readBoolean(input, "modernRenderer", true);
    }

    static boolean readBoolean(Reader input, String name, boolean fallback) throws IOException {
        BufferedReader reader = input instanceof BufferedReader ? (BufferedReader) input : new BufferedReader(input);
        List<String> categories = new ArrayList<String>();
        Boolean setting = null;
        boolean inList = false;
        String line;
        while ((line = reader.readLine()) != null) {
            String value = line.replace("\uFEFF", "").trim();
            if (value.isEmpty() || value.startsWith("#")) continue;
            if (inList) {
                if (value.equals(">")) inList = false;
                continue;
            }
            if (value.endsWith("<")) {
                inList = true;
            } else if (value.endsWith("{")) {
                String category = value.substring(0, value.length() - 1).trim();
                if (category.startsWith("\"") && category.endsWith("\"") && category.length() >= 2) {
                    category = category.substring(1, category.length() - 1);
                }
                if (category.isEmpty() || category.indexOf('{') >= 0 || category.indexOf('}') >= 0) return fallback;
                categories.add(category);
            } else if (value.equals("}")) {
                if (categories.isEmpty()) return fallback;
                categories.remove(categories.size() - 1);
            } else if (categories.size() == 2 && categories.get(0).equals("general")
                    && categories.get(1).equals("settings")) {
                int equals = value.indexOf('=');
                if (equals < 0 || !value.substring(0, equals).trim().equals("B:" + name)) continue;
                String flag = value.substring(equals + 1).trim();
                if (setting != null || !(flag.equals("true") || flag.equals("false"))) return fallback;
                setting = Boolean.valueOf(flag);
            }
        }
        return inList || !categories.isEmpty() || setting == null ? fallback : setting.booleanValue();
    }
}
