package dev.gameplat.common.client.colorcards.audio;

import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.tabletop.animation.PlaybackFrame;
import dev.gameplat.common.client.colorcards.tabletop.playback.PenaltyLandings;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate.Key;
import dev.gameplat.common.game.colorcards.sync.TabletopTracker;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.event.CardEffect.ColorChosen;
import dev.gameplat.engine.games.colorcards.event.CardEffect.WheelStopped;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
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
    // 同桌摸牌可以叠在刚结束的主动作尾音上，后续同层声音只替换本层。
    record Voice(Key key, boolean paper) {
        static Voice of(Key key, TableSounds.Tone tone) {
            return new Voice(key, switch (tone.sample()) {
                // 末张重音走主层，下一笔摸牌或甩牌可以与其同刻起音。
                // 回旋和绽放可接住落牌余音，清空风与重拍同层，在触桌时切断。
                case WHIP, DRAW, TAP, DEAL, STACK, REVERSE, CLOUD -> true;
                case BLOOM, BLOOM_RED, BLOOM_YELLOW, BLOOM_BLUE, BLOOM_GREEN -> true;
                // 弹力带与蓄力贴着主动作，撞击、MAX 和反弹走重拍层，同刻只响一击。
                case TENSION, COMPRESS, SNAP -> true;
                default -> false;
            });
        }
    }

    private record Track(PenaltyLandings timeline, TableSounds sounds) {}

    private record Playing(SoundInstance sound, @Nullable Track track) {
        boolean interrupted(@Nullable Track current) {
            if (track == null) return false;
            // 即使资源包禁用了重拍，或一刻跨过了整段触桌，也不能留下风声。
            if (track.timeline().interrupted()) return true;
            if (sound.getLocation().equals(CardCue.SWIRL.id)) return track != current || !track.sounds().winding();
            return sound.getLocation().equals(CardCue.COMPRESS.id) && (track != current || !track.sounds().charging());
        }
    }

    private final Map<Key, Track> tracks = new HashMap<>();
    private final Map<Voice, Playing> playing = new HashMap<>();
    private final Set<Key> sampled = new HashSet<>();
    private final Map<Voice, TableSounds.Tone> cues = new HashMap<>();
    private int variation;

    void tick(Minecraft mc, ResourceLocation dimension, Vec3 position, long now, MatchSounds.Frame local, boolean priority) {
        var output = mc.getSoundManager();
        var pending = sample(dimension, now);
        playing.entrySet().removeIf(entry -> {
            var key = entry.getKey().key();
            var sound = entry.getValue().sound();
            if (entry.getValue().interrupted(tracks.get(key)) || !inRange(key, dimension, position)
                    || !CardAudio.unmuted(mc, sound.getSource())) {
                output.stop(sound);
                return true;
            }
            return !output.isActive(sound);
        });

        pending.entrySet().removeIf(e -> !inRange(e.getKey().key(), dimension, position)
                || !CardAudio.enabled(mc, e.getValue().sample()));
        if (pending.isEmpty()) return;

        var candidates = new HashSet<Key>();
        pending.keySet().forEach(voice -> candidates.add(voice.key()));
        playing.keySet().forEach(voice -> candidates.add(voice.key()));
        var nearest = nearest(candidates, position, local.key());
        playing.entrySet().removeIf(entry -> {
            if (nearest.contains(entry.getKey().key())) return false;
            output.stop(entry.getValue().sound());
            return true;
        });
        for (var entry : pending.entrySet()) {
            var voice = entry.getKey();
            var key = voice.key();
            if (!nearest.contains(key)) continue;
            float level = gain(key.equals(local.key()) ? 1 : nearest.size(), priority);
            var sound = CardAudio.spatial(entry.getValue(), key, level);
            var previous = playing.put(voice, new Playing(sound, tracks.get(key)));
            if (previous != null) output.stop(previous.sound());
            output.play(sound);
        }
    }

    /** 每刻先消费公开播放进度，再由混音器筛选可听范围。返回的缓存只在本刻有效。 */
    Map<Voice, TableSounds.Tone> sample(ResourceLocation dimension, long now) {
        sampled.clear();
        cues.clear();
        // 同刻可能先收到下一阶段的快照。正常换段保留这一刻的落点，缺包、暂停等中断则丢弃。
        tracks.forEach((key, track) -> {
            if (dimension.equals(key.dimension()) && !track.timeline().interrupted()) {
                track.sounds().landing(now, track.timeline().completedAt()).ifPresent(tone -> add(key, tone));
            }
        });
        tracks.entrySet().removeIf(entry -> !entry.getKey().dimension().equals(dimension)
                || ClientTabletops.landings(dimension, entry.getKey().center()).orElse(null) != entry.getValue().timeline());
        ClientTabletops.visitOpenings(dimension, now, (key, beat) ->
                track(key).opening(beat).ifPresent(tone -> add(key, tone)));
        // 指针在落牌动画结束后仍会旋转。同刻也有动作帧时，优先播放实际动作。
        ClientTabletops.visitWheels(dimension, now, (key, wheel) ->
                track(key).pointer(wheel).ifPresent(tone -> add(key, tone)));
        ClientTabletops.visitFrames(dimension, now, (key, frame) -> sampleFrame(key, frame, now));
        tracks.keySet().retainAll(sampled);
        return cues;
    }

    private void sampleFrame(Key key, PlaybackFrame frame, long now) {
        var track = track(key);
        track.stop(frame).ifPresent(tone -> add(key, tone));
        track.poll(frame).ifPresent(tone -> {
            // 第一张之前就必须洗牌时，回收改走轻纸层，保住同时响起的停针声或上一拍的雷声。
            if (tone.sample() == CardCue.RECYCLE && frame.eventIndex() > 0) {
                var previous = frame.batch().actions().get(frame.actionIndex()).events().get(frame.eventIndex() - 1);
                if (previous instanceof WheelStopped || previous instanceof LightningEffect.Accepted) {
                    cues.put(new Voice(key, true), new TableSounds.Tone(CardCue.RECYCLE, .65f, 1));
                    return;
                }
            }
            add(key, frame.events().get(0) instanceof ColorChosen ? tone.follow(frame, now) : tone);
        });
    }

    private TableSounds track(Key key) {
        sampled.add(key);
        return tracks.computeIfAbsent(key, k -> new Track(ClientTabletops.landings(k.dimension(), k.center())
                .orElseThrow(), new TableSounds(variation++))).sounds();
    }

    private void add(Key key, TableSounds.Tone tone) {
        cues.put(Voice.of(key, tone), tone);
    }

    static boolean inRange(Key key, ResourceLocation dimension, Vec3 position) {
        // 本人拿到结算时，末手可能还在飞。只认公开桌的暂停和移除，不提前截断末手。
        return TabletopTracker.nearby(dimension, position, key.dimension(), key.center())
                && ClientTabletops.at(dimension, key.center()).filter(view ->
                view.tableId().equals(key.tableId()) && view.roundId().equals(key.roundId())
                        && view.phase() != ColorCardsTabletop.Phase.PAUSED).isPresent();
    }

    static Set<Key> nearest(Set<Key> keys, Vec3 position, @Nullable Key local) {
        if (keys.size() <= 2) return keys;
        var order = Comparator.comparing((Key k) -> !k.equals(local))
                .thenComparingDouble(k -> k.center().distToCenterSqr(position))
                .thenComparing(Key::center);
        return Set.copyOf(keys.stream().sorted(order).limit(2).toList());
    }

    static float gain(int tables, boolean foreground) {
        return (tables > 1 ? .72f : 1) * (foreground ? .72f : 1);
    }

    void clear(SoundManager output) {
        playing.values().forEach(clip -> output.stop(clip.sound()));
        playing.clear();
        tracks.clear();
        sampled.clear();
        cues.clear();
    }
}
