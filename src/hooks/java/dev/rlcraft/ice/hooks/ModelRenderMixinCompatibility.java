package dev.rlcraft.ice.hooks;

/** Later mixins need the drawing calls inside the original named render methods. */
final class ModelRenderMixinCompatibility {
    private ModelRenderMixinCompatibility() { }

    static boolean present(String mixinResource) {
        return ModelRenderMixinCompatibility.class.getClassLoader().getResource(mixinResource) != null;
    }

    static void preserveInjectionPoints(String mixinResource) {
        if (present(mixinResource)) {
            throw new OptimizerAdapterSkippedException("保留模型绘制注入点：" + mixinResource);
        }
    }
}
