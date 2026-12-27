package dev.gameplat.common.client.colorcards.hand;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.effect.EffectFrame;
import dev.gameplat.common.client.colorcards.tabletop.animation.CardFlight;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.screen.MatchDisplay;
import dev.gameplat.common.client.colorcards.hand.PlayLaunch.Origin;
import dev.gameplat.common.client.colorcards.tabletop.animation.CardMotion;
import dev.gameplat.common.client.colorcards.tabletop.animation.PlaybackFrame;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate.Key;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.List;

/** 第一人称近景与桌面共用同一份采样。屏幕坐标只在本机短暂使用。 */
public record LocalThrow(List<PlayLaunch.Source> sources, @Nullable PlaybackFrame frame,
                         int width, int height, float dx, float dy, boolean outside) {
    public record Paper(float x, float y, float width, float height) {}

    // 1.20.1 Camera 以 +Z 为前、+X 为左。透视矩阵以 -Z 为前、+X 为右。
    static Quaternionf viewAxes(Quaternionf camera) {
        return new Quaternionf(camera).rotateY((float) Math.PI);
    }

    /** 根据桌心相对于当前视线的方位决定出画方向，不写玩家朝向。 */
    @Nullable
    public static LocalThrow sample(BlockPos center, long now) {
        var mc = Minecraft.getInstance();
        var state = ClientColorCards.current().orElse(null);
        if (state == null || !state.center().equals(center) || mc.level == null || mc.player == null
                || !mc.level.dimension().location().equals(state.dimension())) return null;
        var launch = ClientColorCards.playLaunch();
        if (!launch.hasRelease()) return null;
        now = EffectFrame.time(now);
        var camera = mc.gameRenderer.getMainCamera();
        if (camera.isDetached() || camera.getEntity() != mc.player || !MatchDisplay.mountedHere(mc, state)
                || mc.options.hideGui || !mc.isWindowActive() || mc.getOverlay() != null
                || !ClientColorCards.expanded() || ClientColorCards.folded()) {
            launch.cancelVisual();
            return null;
        }
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
        var frame = ClientTabletops.playbackAt(state.dimension(), center, now).orElse(null);
        var key = new Key(state.dimension(), center, state.tableId(), state.roundId());
        var cards = launch.origins(key, frame, w, h, now);
        if (cards.isEmpty()) {
            cards = launch.waiting(now);
            if (cards.isEmpty()) return null;
            frame = null;
        }
        Vec3 relative = Vec3.atBottomCenterOf(center).add(0, 1, 0).subtract(camera.getPosition());
        Vector3f local = relative.toVector3f().rotate(viewAxes(camera.rotation()).conjugate());
        float tan = (float) Math.tan(Math.toRadians(mc.options.fov().get() * .5));
        float vertical = Math.max(.01f, -local.z) * tan;
        float dx = local.x / (vertical * w / h);
        float dy = -local.y / vertical;
        boolean outside = local.z >= 0 || Math.abs(dx) > 1 || Math.abs(dy) > 1;
        float norm = Math.max(1, Math.max(Math.abs(dx), Math.abs(dy)));
        if (local.z >= 0 && norm == 1) dy = 1;
        return new LocalThrow(cards, frame, w, h, dx / norm, dy / norm, outside);
    }

    @Nullable
    public Origin origin(CardFlight flight) {
        return outside ? null : source(flight);
    }

    public boolean inOverlay(CardFlight flight) {
        return flight.progress() < handoff() && source(flight) != null;
    }

    @Nullable
    private Origin source(CardFlight flight) {
        if (frame == null || flight.face().isEmpty() || flight.index() >= sources.size()) return null;
        var source = sources.get(flight.index());
        return source.face().equals(flight.face().get()) ? source.origin().orElse(null) : null;
    }

    public CardMotion.Release release(Origin origin, BlockPos center) {
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        var projection = RenderSystem.getProjectionMatrix();
        var eye = camera.getPosition().subtract(center.getX(), center.getY(), center.getZ()).toVector3f();
        return release(origin, eye, viewAxes(camera.rotation()), projection.m00(), projection.m11());
    }

    public float handoff() {
        return outside ? .5f : CardMotion.HAND_OFF;
    }

    public float progress(int i) {
        return frame == null ? -1 : frame.launchProgress(i);
    }

    public Paper paper(Origin origin, float progress) {
        float startX = origin.x() + origin.width() * .5f;
        float startY = origin.y() + origin.height() * .5f;
        float t = Math.max(0, Math.min(1, progress / handoff()));
        float acceleration = t * (.45f + .55f * t);
        float x = (1 + dx) * width * .5f;
        float y = (1 + dy) * height * .5f;
        if (outside) {
            x += dx * (width + origin.width());
            y += dy * (height + origin.height());
        } else {
            x = startX + (x - startX) * .23f;
            y = Math.min(y, startY - origin.height() * 1.15f);
        }
        float shrink = 1 - (outside ? .58f : .22f) * t;
        return new Paper(startX + (x - startX) * acceleration, startY + (y - startY) * acceleration,
                origin.width() * shrink, origin.height() * shrink);
    }

    /** 由实际透视投影反算近景牌心和宽度。相机空间前方为 -Z。 */
    public CardMotion.Release release(Origin origin, Vector3f eye, Quaternionf camera, float px, float py) {
        var paper = paper(origin, CardMotion.HAND_OFF);
        float depth = .52f;
        var center = new Vector3f((2 * paper.x() / width - 1) * depth / px,
                (1 - 2 * paper.y() / height) * depth / py, -depth).rotate(camera).add(eye);
        float scale = 2 * paper.width() * depth / (width * px * (float) TabletopLayout.CARD_WIDTH);
        return new CardMotion.Release(center, new Quaternionf(camera), scale);
    }
}
