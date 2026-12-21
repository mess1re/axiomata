package me.mss1r.axiomata.blueprint.client.renderer;

import com.mojang.logging.LogUtils;

import java.lang.reflect.Method;

// Shadow cameras also visit entity renderers. Only the player's view should queue a plan.
final class ConstructionShaderPass {
    private static Iris iris = findIris();

    static boolean isShadow() {
        if (iris == null) return false;
        try {
            return (boolean) iris.shadow.invoke(iris.api);
        } catch (ReflectiveOperationException e) {
            LogUtils.getLogger().warn("Could not query the shadow pass", e);
            iris = null;
            return false;
        }
    }

    private record Iris(Object api, Method shadow) {}

    private static Iris findIris() {
        try {
            Class<?> type = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            return new Iris(type.getMethod("getInstance").invoke(null), type.getMethod("isRenderingShadowPass"));
        } catch (ClassNotFoundException absent) {
            return null;
        } catch (ReflectiveOperationException | LinkageError e) {
            LogUtils.getLogger().warn("Could not load the Iris API for construction highlights", e);
            return null;
        }
    }
}
