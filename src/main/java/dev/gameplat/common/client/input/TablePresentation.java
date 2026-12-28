package dev.gameplat.common.client.input;

import dev.gameplat.engine.GameId;

import javax.annotation.Nullable;
import java.util.Objects;

/** 一次只展示一个桌游层。房间和游戏分通道到达，已验证的对局视图优先于准备面板。 */
public record TablePresentation(Layer layer, @Nullable GameId game, boolean shortcuts, boolean hideHotbar) {
    public enum Layer { COVERED, WORLD, ROOM, HUD, SCREEN }

    public static final TablePresentation COVERED = new TablePresentation(Layer.COVERED, null, false, false);
    public static final TablePresentation WORLD = new TablePresentation(Layer.WORLD, null, false, false);
    public static final TablePresentation ROOM = new TablePresentation(Layer.ROOM, null, false, false);

    public static TablePresentation match(GameId game, boolean pointer, boolean shortcuts, boolean timed) {
        return new TablePresentation(pointer ? Layer.SCREEN : Layer.HUD, Objects.requireNonNull(game),
                shortcuts, pointer && timed);
    }

    public static boolean covered(boolean focused, boolean overlay, boolean otherScreen) {
        return !focused || overlay || otherScreen;
    }

    /** 同步过渡期若两个私人视图同时声称有效，不按注册先后猜测输入归属。 */
    public static TablePresentation choose(boolean room, Iterable<TablePresentation> matches) {
        var result = room ? ROOM : WORLD;
        for (var match : matches) {
            if (match.game == null) continue;
            if (result.game != null) return WORLD;
            result = match;
        }
        return result;
    }

    public boolean acceptsShortcuts(boolean world, boolean matchingScreen) {
        return shortcuts && (layer == Layer.HUD && world || layer == Layer.SCREEN && matchingScreen);
    }
}
