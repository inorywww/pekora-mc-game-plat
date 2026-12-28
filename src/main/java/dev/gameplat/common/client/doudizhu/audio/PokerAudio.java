package dev.gameplat.common.client.doudizhu.audio;

import dev.gameplat.common.client.doudizhu.PokerMotion;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 客户端主线程调用。桌面声音按坐标衰减，个人声音仅来自本人连续收到的视图。 */
public final class PokerAudio {
    private record Location(ResourceLocation dimension, BlockPos center) {}

    private record Track(UUID table, UUID round, PokerSounds sounds, Channel channel) {}

    private static final Map<Location, Track> TABLES = new HashMap<>();
    private static final Channel LOCAL = new Channel();
    private static ResourceLocation dimension;
    private static PokerCue pending;

    private PokerAudio() {}

    public static void table(DoudizhuBoard board, @Nullable PokerMotion motion) {
        var key = new Location(board.dimension(), board.center().immutable());
        var previous = TABLES.get(key);
        if (previous != null) {
            if (motion == null && !board.paused() && previous.table().equals(board.tableId())
                    && previous.round().equals(board.roundId())) {
                previous.sounds().end();
                return;
            }
            remove(key.dimension(), key.center());
        }
        if (!board.paused() && motion != null) {
            TABLES.put(key, new Track(board.tableId(), board.roundId(), new PokerSounds(motion), new Channel()));
        }
    }

    public static void remove(ResourceLocation dimension, BlockPos center) {
        var track = TABLES.remove(new Location(dimension, center));
        if (track != null) track.channel().stop();
    }

    public static void personal(@Nullable DoudizhuView before, @Nullable DoudizhuView next) {
        if (!PokerSounds.continuing(before, next) || !before.actions().isEmpty() && next.actions().isEmpty()) {
            clearLocal();
        }
        PokerSounds.personal(before, next).ifPresent(cue -> {
            LOCAL.stop();
            dimension = next.board().dimension();
            pending = cue;
        });
    }

    public static void tick(Minecraft mc, long now) {
        if (mc.player == null || !mc.player.isAlive() || mc.level == null || mc.getConnection() == null) {
            clear();
            return;
        }
        var world = mc.level.dimension().location();
        if (world.equals(dimension)) {
            LOCAL.update(mc);
            if (pending != null) {
                LOCAL.play(mc, pending, null);
                pending = null;
            }
        } else if (dimension != null) clearLocal();

        TABLES.forEach((key, track) -> {
            var channel = track.channel();
            var beat = track.sounds().poll(now);
            if (!key.dimension().equals(world) || key.center().distToCenterSqr(mc.player.position()) >= 8 * 8) {
                channel.stop();
                return;
            }
            channel.update(mc);
            beat.ifPresent(cue -> channel.play(mc, cue, key.center()));
        });
    }

    public static void clear() {
        clearLocal();
        TABLES.values().forEach(track -> track.channel().stop());
        TABLES.clear();
    }

    private static void clearLocal() {
        LOCAL.stop();
        pending = null;
        dimension = null;
    }

    /** 只停止本通道创建的实例。末手爆破与麦浪可以同时存在。 */
    private static final class Channel {
        private final List<SoundInstance> playing = new ArrayList<>();
        private SoundManager output;

        void stop() {
            for (var sound : playing) output.stop(sound);
            playing.clear();
            output = null;
        }

        void update(Minecraft mc) {
            if (playing.isEmpty()) return;
            if (mc.options.getSoundSourceVolume(SoundSource.MASTER) <= 0
                    || mc.options.getSoundSourceVolume(playing.get(0).getSource()) <= 0) {
                stop();
            } else {
                playing.removeIf(sound -> !output.isActive(sound));
            }
        }

        void play(Minecraft mc, PokerCue cue, @Nullable BlockPos center) {
            var manager = mc.getSoundManager();
            if (!cue.enabled(mc.options.getSoundSourceVolume(SoundSource.MASTER),
                    mc.options.getSoundSourceVolume(cue.source), id -> {
                        var event = manager.getSoundEvent(id);
                        return event != null && event.getWeight() > 0;
                    })) return;
            boolean local = center == null;
            var pos = local ? Vec3.ZERO : Vec3.atCenterOf(center);
            var sound = new SimpleSoundInstance(cue.id, cue.source, cue.volume, 1, SoundInstance.createUnseededRandom(),
                    false, 0, local ? SoundInstance.Attenuation.NONE : SoundInstance.Attenuation.LINEAR,
                    pos.x, pos.y, pos.z, local);
            output = manager;
            playing.add(sound);
            output.play(sound);
        }
    }
}
