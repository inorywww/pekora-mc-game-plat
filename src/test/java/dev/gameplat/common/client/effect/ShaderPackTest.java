package dev.gameplat.common.client.effect;

import org.junit.Test;

import static org.junit.Assert.*;

public class ShaderPackTest {
    public static final class Api {
        private static final Api INSTANCE = new Api();
        private boolean active;
        private boolean shadow;
        private boolean reloading;

        public static Api getInstance() { return INSTANCE; }

        public boolean isShaderPackInUse() {
            if (reloading) throw new IllegalStateException("reloading");
            return active;
        }

        public boolean isRenderingShadowPass() { return shadow; }
    }

    @Test
    public void mainClientHasNoRequiredShaderMod() {
        assertFalse(ShaderPack.active());
        assertFalse(ShaderPack.shadowPass());
        assertThrows(NoSuchMethodException.class, () -> ShaderPack.bind(Object.class));
    }

    @Test
    public void installationIsNotActivationAndNeitherResultIsCachedAcrossReloads() throws Exception {
        var probe = ShaderPack.bind(Api.class);
        var api = Api.getInstance();
        assertFalse(probe.query(false));
        api.active = true;
        assertTrue(probe.query(false));
        assertFalse(probe.query(true));
        api.shadow = true;
        assertTrue(probe.query(true));
        api.shadow = false;
        api.reloading = true;
        assertFalse(probe.query(false));
        api.reloading = false;
        assertTrue(probe.query(false));
        api.active = false;
        assertFalse(probe.query(false));
    }
}
