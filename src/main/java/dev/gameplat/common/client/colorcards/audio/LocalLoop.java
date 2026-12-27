package dev.gameplat.common.client.colorcards.audio;

import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate.Key;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.SoundManager;

import javax.annotation.Nullable;

/** 一条跟随本席的循环声。调音量不重启声源，切桌和重载后只恢复当前时刻的环境声。 */
final class LocalLoop {
    private final CardCue cue;
    private Voice voice;

    LocalLoop(CardCue cue) {
        this.cue = cue;
    }

    void update(Minecraft mc, @Nullable Key key, float gain) {
        var output = mc.getSoundManager();
        if (key == null || gain <= .001f || !CardAudio.enabled(mc, cue)) {
            clear(output);
            return;
        }
        if (voice == null || !voice.key.equals(key) || !output.isActive(voice)) {
            clear(output);
            voice = new Voice(cue, key, gain);
            output.play(voice);
        } else {
            voice.setGain(gain);
        }
    }

    void clear(SoundManager output) {
        if (voice == null) return;
        voice.end();
        output.stop(voice);
        voice = null;
    }

    static final class Voice extends AbstractSoundInstance implements TickableSoundInstance {
        private final Key key;
        private final float base;

        Voice(CardCue cue, Key key, float gain) {
            super(cue.id, cue.source, SoundInstance.createUnseededRandom());
            this.key = key;
            base = cue.volume;
            looping = relative = true;
            attenuation = Attenuation.NONE;
            setGain(gain);
        }

        void setGain(float gain) {
            volume = base * Math.max(0, Math.min(1, gain));
        }

        void end() {
            looping = false;
        }

        @Override public boolean isStopped() {
            return !looping;
        }

        @Override public void tick() {
            // CardAudio 已按客户端刻更新增益。仅用可更新声音让 MC 把实际增益送至正在播放的声源。
        }
    }
}
