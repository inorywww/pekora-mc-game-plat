package dev.gameplat.common.client.colorcards.audio;

import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate.Key;
import dev.gameplat.common.game.colorcards.sync.TabletopTracker;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** 只管理本模组的声音实例，换桌、离场、暂停都不影响原版或其他模组。 */
final class TableMix {
    private final Map<Key, TableSounds> tracks = new HashMap<>();
    private final Map<Key, SoundInstance> playing = new HashMap<>();
    private final Set<Key> sampled = new HashSet<>();
    private final Map<Key, TableSounds.Tone> cues = new HashMap<>();

    void tick(Minecraft mc, ResourceLocation dimension, Vec3 position, long now, MatchSounds.Frame local) {
        var output = mc.getSoundManager();
        var settled = local.finished() ? local.key() : null;
        playing.entrySet().removeIf(entry -> {
            if (!inRange(entry.getKey(), dimension, position, settled)
                    || !CardAudio.unmuted(mc, entry.getValue().getSource())) {
                output.stop(entry.getValue());
                return true;
            }
            return !output.isActive(entry.getValue());
        });

        var pending = sample(dimension, now);
        pending.entrySet().removeIf(e -> !inRange(e.getKey(), dimension, position, settled)
                || !CardAudio.enabled(mc, e.getValue().sample()));
        if (pending.isEmpty()) return;

        // 同刻先选最近的两桌，再提交给音频引擎。被略过的声音不在以后补播。
        var candidates = new HashSet<>(playing.keySet());
        candidates.addAll(pending.keySet());
        var nearest = nearest(candidates, position);
        playing.entrySet().removeIf(entry -> {
            if (nearest.contains(entry.getKey()) && !pending.containsKey(entry.getKey())) return false;
            output.stop(entry.getValue());
            return true;
        });
        for (var key : nearest) {
            var tone = pending.get(key);
            if (tone == null) continue;
            boolean foreground = local.prompt() != null || local.shared() != null;
            var sound = CardAudio.spatial(tone, key, gain(nearest.size(), foreground));
            playing.put(key, sound);
            output.play(sound);
        }
    }

    /** 每刻先消费公开播放进度，再由混音器筛选可听范围。返回的缓存只在本刻有效。 */
    Map<Key, TableSounds.Tone> sample(ResourceLocation dimension, long now) {
        sampled.clear();
        cues.clear();
        // 指针在落牌动画结束后仍会旋转。同刻也有动作帧时，优先播放实际动作。
        ClientTabletops.visitWheels(dimension, now, (key, wheel) -> {
            sampled.add(key);
            tracks.computeIfAbsent(key, ignored -> new TableSounds()).pointer(wheel)
                    .ifPresent(tone -> cues.put(key, tone));
        });
        ClientTabletops.visitFrames(dimension, now, (key, frame) -> {
            sampled.add(key);
            tracks.computeIfAbsent(key, ignored -> new TableSounds()).poll(frame)
                    .ifPresent(tone -> cues.put(key, tone));
        });
        tracks.keySet().retainAll(sampled);
        return cues;
    }

    static boolean inRange(Key key, ResourceLocation dimension, Vec3 position, @Nullable Key settled) {
        return !key.equals(settled)
                && TabletopTracker.nearby(dimension, position, key.dimension(), key.center())
                && ClientTabletops.at(dimension, key.center()).filter(view ->
                view.tableId().equals(key.tableId()) && view.roundId().equals(key.roundId())
                        && view.phase() == ColorCardsTabletop.Phase.PLAYING).isPresent();
    }

    static Set<Key> nearest(Set<Key> keys, Vec3 position) {
        if (keys.size() <= 2) return keys;
        var order = Comparator.comparingDouble((Key k) -> k.center().distToCenterSqr(position))
                .thenComparing(Key::center);
        return Set.copyOf(keys.stream().sorted(order).limit(2).toList());
    }

    static float gain(int tables, boolean foreground) {
        return (tables > 1 ? .72f : 1) * (foreground ? .72f : 1);
    }

    void clear(SoundManager output) {
        playing.values().forEach(output::stop);
        playing.clear();
        tracks.clear();
        sampled.clear();
        cues.clear();
    }
}
