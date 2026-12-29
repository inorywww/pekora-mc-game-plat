package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.forge.GamePlat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** 每桌只从公开同步播放一次世界声。本人通道另算决定、牌力和结果，离桌即停止。 */
final class HoldemAudio {
    private final List<SoundInstance> playing = new ArrayList<>();
    private SoundManager output;
    private HoldemSounds cues = new HoldemSounds();
    private HoldemState previous;

    void clear() {
        stop();
        previous = null;
        cues = new HoldemSounds();
    }

    private void stop() {
        for (var sound : playing) output.stop(sound);
        playing.clear();
        output = null;
    }

    static boolean audible(double distanceSquared, float master, float volume) {
        return distanceSquared < 64 && master > 0 && volume > 0;
    }

    void tick(Minecraft mc, HoldemState state, HoldemFrame.Sample sample, long now, boolean local) {
        if (state == null || local && state.self() < 0 || mc.level == null || mc.player == null
                || !mc.player.isAlive() || !state.dimension().equals(mc.level.dimension().location())) {
            if (previous != null) clear();
            return;
        }
        if (state != previous) {
            if (previous != null && (!previous.tableId().equals(state.tableId())
                    || !previous.roundId().equals(state.roundId()) || previous.self() != state.self()
                    || previous.view().handNumber() != state.view().handNumber())) clear();
            previous = state;
        }
        if (state.paused()) {
            stop();
            return;
        }
        var frame = sample.at(state, now);
        var sound = local ? cues.personal(state, frame, now) : cues.table(frame, now);
        var category = local ? SoundSource.PLAYERS : SoundSource.BLOCKS;
        if (!audible(local ? 0 : state.center().distToCenterSqr(mc.player.position()),
                mc.options.getSoundSourceVolume(SoundSource.MASTER), mc.options.getSoundSourceVolume(category))) {
            stop();
            return;
        }
        if (!playing.isEmpty()) playing.removeIf(instance -> !output.isActive(instance));
        if (sound != null) play(mc, sound, category, local ? Vec3.ZERO : Vec3.atCenterOf(state.center()));
    }

    void click(Minecraft mc) {
        if (audible(0, mc.options.getSoundSourceVolume(SoundSource.MASTER),
                mc.options.getSoundSourceVolume(SoundSource.PLAYERS))) play(mc, "click", SoundSource.PLAYERS, Vec3.ZERO);
    }

    private void play(Minecraft mc, String name, SoundSource category, Vec3 pos) {
        boolean local = category == SoundSource.PLAYERS;
        String bank = name.equals("win") || name.equals("end") ? "color_cards." : "texas_holdem.";
        var id = ResourceLocation.tryBuild(GamePlat.MOD_ID, bank + name);
        var manager = mc.getSoundManager();
        var event = manager.getSoundEvent(id);
        if (event == null || event.getWeight() == 0) return;
        var sound = new SimpleSoundInstance(id, category, local ? .52f : .74f, 1,
                SoundInstance.createUnseededRandom(), false, 0,
                local ? SoundInstance.Attenuation.NONE : SoundInstance.Attenuation.LINEAR, pos.x, pos.y, pos.z, local);
        output = manager;
        playing.add(sound);
        manager.play(sound);
    }
}
