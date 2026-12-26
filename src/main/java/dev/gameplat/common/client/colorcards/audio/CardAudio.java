package dev.gameplat.common.client.colorcards.audio;

import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate.Key;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** 客户端刻驱动。声音从不回传服务器，也不依赖玩家是否展开操作界面。 */
public final class CardAudio {
    private static final TableMix TABLES = new TableMix();
    private static final MatchSounds MATCH = new MatchSounds();
    private static MatchSounds.Frame last = MatchSounds.Frame.QUIET;
    private static SoundInstance personal;
    private static SoundInstance shared;

    private CardAudio() {}

    public static void tick(Minecraft mc, long now) {
        var output = mc.getSoundManager();
        if (mc.level == null || mc.player == null || !mc.player.isAlive() || mc.getConnection() == null) {
            clear(output);
            return;
        }
        var dimension = mc.level.dimension().location();
        var position = mc.player.position();
        var frameNow = MATCH.poll(dimension, mc.player.getUUID(), now);
        local(mc, frameNow);
        TABLES.tick(mc, dimension, position, now, frameNow);
    }

    private static void local(Minecraft mc, MatchSounds.Frame next) {
        var output = mc.getSoundManager();
        boolean reset = next.key() == null || !next.key().equals(last.key()) || next.finished() != last.finished()
                || !unmuted(mc, SoundSource.PLAYERS);
        if (personal != null && (reset || next.decision() != last.decision() || next.prompt() != null)) {
            output.stop(personal);
            personal = null;
        }
        if (shared != null && (reset || next.shared() != null)) {
            output.stop(shared);
            shared = null;
        }
        if (next.prompt() != null && enabled(mc, next.prompt())) {
            personal = relative(next.prompt(), 1);
            output.play(personal);
        }
        if (next.shared() != null && enabled(mc, next.shared())) {
            shared = relative(next.shared(), next.prompt() == null ? 1 : .62f);
            output.play(shared);
        }
        last = next;
    }

    // 静音也消费本次事件。恢复音量时不补播，资源包移除单项声音时只保留画面。
    static boolean unmuted(Minecraft mc, SoundSource category) {
        return audible(mc.options.getSoundSourceVolume(SoundSource.MASTER), mc.options.getSoundSourceVolume(category));
    }

    static boolean enabled(Minecraft mc, CardCue cue) {
        if (!unmuted(mc, cue.source)) return false;
        var sounds = mc.getSoundManager().getSoundEvent(cue.id);
        return sounds != null && sounds.getWeight() > 0;
    }

    static boolean audible(float master, float category) {
        return master > 0 && category > 0;
    }

    static SoundInstance relative(CardCue cue, float gain) {
        return new SimpleSoundInstance(cue.id, cue.source, cue.volume * gain, 1, SoundInstance.createUnseededRandom(),
                false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
    }

    static SoundInstance spatial(TableSounds.Tone tone, Key key, float gain) {
        var cue = tone.sample();
        Vec3 p = Vec3.atCenterOf(key.center());
        return new SimpleSoundInstance(cue.id, cue.source, cue.volume * tone.gain() * gain, tone.pitch(),
                SoundInstance.createUnseededRandom(),
                false, 0, SoundInstance.Attenuation.LINEAR, p.x, p.y, p.z, false);
    }

    public static void clear(SoundManager output) {
        if (personal != null) output.stop(personal);
        if (shared != null) output.stop(shared);
        personal = shared = null;
        last = MatchSounds.Frame.QUIET;
        MATCH.reset();
        TABLES.clear(output);
    }
}
