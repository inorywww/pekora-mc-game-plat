package dev.gameplat.common.client.effect;

import com.mojang.logging.LogUtils;

import java.lang.reflect.Method;
import javax.annotation.Nullable;

/** 只解析一次可选的 Iris/Oculus 客户端 API。光影包可热切换，不能把安装状态当作启用状态。 */
public final class ShaderPack {
    @Nullable private static final ShaderPack INSTANCE = discover();

    private final Object api;
    private final Method enabled;
    private final Method shadow;

    private ShaderPack(Object api, Method enabled, Method shadow) {
        this.api = api;
        this.enabled = enabled;
        this.shadow = shadow;
    }

    @Nullable
    private static ShaderPack discover() {
        try {
            return bind(Class.forName("net.irisshaders.iris.api.v0.IrisApi"));
        } catch (ClassNotFoundException absent) {
            return null;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
            LogUtils.getLogger().warn("Iris API unavailable, using standard world rendering", failure);
            return null;
        }
    }

    static ShaderPack bind(Class<?> type) throws ReflectiveOperationException {
        return new ShaderPack(type.getMethod("getInstance").invoke(null),
                type.getMethod("isShaderPackInUse"), type.getMethod("isRenderingShadowPass"));
    }

    public static boolean active() {
        return INSTANCE != null && INSTANCE.query(false);
    }

    public static boolean shadowPass() {
        return INSTANCE != null && INSTANCE.query(true);
    }

    boolean query(boolean shadowPass) {
        try {
            return Boolean.TRUE.equals((shadowPass ? shadow : enabled).invoke(api));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            // 管线重建期间允许短暂不可用，下一帧重新查询。
            return false;
        }
    }
}
