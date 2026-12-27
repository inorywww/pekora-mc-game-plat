package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.hand.CardHandLayout.Slot;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 绘制层的小幅位移不改变命中，划过的牌按各自离开时的高度平滑回落。 */
final class HandMotion {
    record Pose(float emphasis, float tilt, float offsetX, float offsetY) {}

    private static final class Track {
        boolean hovered;
        float from;
        float tilt;
        long change;
        boolean selected;
        long click;
        boolean charging;
        long press;

        Track(boolean selected) {
            this.selected = selected;
            click = -500;
        }

        float level(long now) {
            float t = Math.max(0, Math.min(1, (now - change) / 100f));
            return from + ((hovered ? 1 : 0) - from) * t * (2 - t);
        }

        void update(Slot slot, boolean over, double x, long now) {
            if (over != hovered) {
                from = level(now);
                change = now;
                hovered = over;
            }
            if (over) {
                double position = (x - slot.x()) * 2 / slot.width() - 1;
                tilt = 3 * (float) Math.max(-1, Math.min(1, position));
            }
            if (selected != slot.selected()) {
                selected = slot.selected();
                click = now;
            }
        }

        float dip(boolean pending, long now) {
            if (pending && !charging) press = now;
            charging = pending;
            if (pending) return 3 * Math.max(0, Math.min(1, (230 - (now - press)) / 125f));
            if (!selected) return 0;
            // 前 45ms 轻压，随后在上浮末段越过目标一点再归位。
            float t = (now - click) / 180f;
            if (t < 0 || t >= 1) return 0;
            return t < .25f ? 3 * (1 - t * 4) : -3 * (float) Math.sin(Math.PI * (t - .25f) / .75f);
        }
    }

    private final Map<String, Track> tracks = new HashMap<>();

    void reset() {
        tracks.clear();
    }

    void update(List<Slot> slots, String hovered, double mouseX, long now) {
        for (var slot : slots) {
            String id = slot.card().id();
            tracks.computeIfAbsent(id, ignored -> new Track(slot.selected()))
                    .update(slot, id.equals(hovered), mouseX, now);
        }
        if (tracks.size() > slots.size()) {
            tracks.keySet().removeIf(id -> slots.stream().noneMatch(slot -> slot.card().id().equals(id)));
        }
    }

    Pose pose(List<Slot> slots, int index, boolean pending, long now) {
        var slot = slots.get(index);
        var track = tracks.get(slot.card().id());
        float level = track.level(now);
        float slide = neighbor(slots, index, index - 1, now) - neighbor(slots, index, index + 1, now);
        return new Pose(level, track.tilt * level, slide * 2.5f, track.dip(pending, now));
    }

    private float neighbor(List<Slot> slots, int index, int other, long now) {
        if (other < 0 || other >= slots.size()) return 0;
        var next = slots.get(other);
        if (Math.abs(next.y() - slots.get(index).y()) > next.height() / 2) return 0;
        return tracks.get(next.card().id()).level(now);
    }
}
