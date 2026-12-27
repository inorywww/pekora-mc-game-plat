package dev.gameplat.common.client.colorcards.audio;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.colorcards.screen.MatchDisplay;
import dev.gameplat.common.client.colorcards.tabletop.weather.StormSky;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate.Key;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** 操作声即时触发，提醒与公共桌面由客户端刻驱动。声音均不回传服务器。 */
public final class CardAudio {
    private static final TableMix TABLES = new TableMix();
    private static final LocalLoop WIND = new LocalLoop(CardCue.STORM_WIND);
    private static final MatchSounds MATCH = new MatchSounds();
    private static MatchSounds.Frame last = MatchSounds.Frame.QUIET;
    private static final GestureSounds GESTURES = new GestureSounds();
    private static SoundInstance gesture;
    private static long priorityUntil;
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
        // 下椅和服务端撤销私牌可能跨刻到达。先停本人提示，附近的桌面声仍按距离混音。
        MatchSounds.Frame frameNow;
        if (ClientColorCards.current().filter(view -> MatchDisplay.mountedHere(mc, view)).isPresent()) {
            frameNow = MATCH.poll(dimension, mc.player.getUUID(), now);
        } else {
            MATCH.reset();
            frameNow = MatchSounds.Frame.QUIET;
        }
        boolean settle = ClientColorCards.handArrival().takeSettle(now);
        local(mc, frameNow, now);
        if (settle && frameNow.key() != null && !frameNow.finished()) gesture(CardCue.SETTLE);
        boolean priority = now < priorityUntil || frameNow.shared() != null;
        // 轻风只跟随本席天色，换目标、传递或判定都不重启。提醒时降低风声，避免盖住短促提示。
        WIND.update(mc, frameNow.key(), StormSky.current().intensity() * (priority ? .55f : 1));
        TABLES.tick(mc, dimension, position, now, frameNow, priority);
    }

    /** 只由本机交互触发，不影响本席提醒与全桌通知的实例。 */
    public static void gesture(CardCue cue) {
        var mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || mc.level == null || mc.isPaused()) return;
        var view = ClientColorCards.current().orElse(null);
        if (view == null || !view.dimension().equals(mc.level.dimension().location())
                || view.personal().isEmpty() || !MatchDisplay.mountedHere(mc, view)
                || view.table().filter(table -> !table.paused()).isEmpty()) return;
        long now = Util.getMillis();
        var sound = GESTURES.accept(cue, now);
        if (sound == null || !enabled(mc, sound)) return;
        var output = mc.getSoundManager();
        if (gesture != null) output.stop(gesture);
        gesture = relative(sound, now < priorityUntil ? .60f : 1, GESTURES.nextPitch(sound));
        output.play(gesture);
    }

    private static void local(Minecraft mc, MatchSounds.Frame next, long now) {
        var output = mc.getSoundManager();
        boolean reset = next.key() == null || !next.key().equals(last.key()) || next.finished() != last.finished()
                || !unmuted(mc, SoundSource.PLAYERS);
        if (reset) {
            if (gesture != null) output.stop(gesture);
            gesture = null;
            priorityUntil = 0;
            GESTURES.reset();
        }
        if (personal != null && (reset || next.decision() != last.decision() || next.prompt() != null)) {
            output.stop(personal);
            personal = null;
        }
        if (shared != null && (reset || next.shared() != null)) {
            output.stop(shared);
            shared = null;
        }
        if (next.prompt() != null && enabled(mc, next.prompt())) {
            priorityUntil = now + 320;
            personal = relative(next.prompt(), 1);
            output.play(personal);
        }
        if (next.shared() != null && enabled(mc, next.shared())) {
            shared = relative(next.shared(), now < priorityUntil ? .62f : 1);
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
        return available(mc.getSoundManager().getSoundEvent(cue.id));
    }

    static boolean available(@Nullable WeighedSoundEvents sounds) {
        return sounds != null && sounds.getWeight() > 0;
    }

    static boolean audible(float master, float category) {
        return master > 0 && category > 0;
    }

    static SoundInstance relative(CardCue cue, float gain) {
        return relative(cue, gain, 1);
    }

    private static SoundInstance relative(CardCue cue, float gain, float pitch) {
        return new SimpleSoundInstance(cue.id, cue.source, cue.volume * gain, pitch, SoundInstance.createUnseededRandom(),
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
        if (gesture != null) output.stop(gesture);
        personal = shared = gesture = null;
        priorityUntil = 0;
        GESTURES.reset();
        last = MatchSounds.Frame.QUIET;
        MATCH.reset();
        TABLES.clear(output);
        WIND.clear(output);
        StormSky.clear();
    }
}
