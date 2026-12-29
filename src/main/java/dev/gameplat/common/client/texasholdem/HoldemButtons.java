package dev.gameplat.common.client.texasholdem;

import net.minecraft.network.chat.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/** 每帧重建操作。跨帧只记住控件身份，松开时使用当前帧的回调。 */
final class HoldemButtons {
    record Target(int x, int y, int width, Component label) {
        boolean contains(double px, double py) {
            return hit(x, y, width, px, py);
        }
    }

    private final Map<Target, Runnable> active = new LinkedHashMap<>();

    static boolean hit(int x, int y, int width, double px, double py) {
        return px >= x && px < x + width && py >= y && py < y + 20;
    }

    void clear() { active.clear(); }

    Target add(int x, int y, int width, Component label, Runnable action) {
        var target = new Target(x, y, width, label);
        if (action != null) active.put(target, action);
        return target;
    }

    Target at(double x, double y) {
        for (var target : active.keySet()) if (target.contains(x, y)) return target;
        return null;
    }

    Runnable released(Target original, double x, double y) {
        return original.equals(at(x, y)) ? active.get(original) : null;
    }
}
