package dev.gameplat.common.client.doudizhu;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.gameplat.common.client.doudizhu.animation.TableAnimation;
import dev.gameplat.common.client.effect.LastCardMarker;
import dev.gameplat.common.client.ui.LastCardNotice;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.common.world.table.TableBlockEntity;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** 余牌取自公开桌面。个人视图只用于确认本桌本局的观看权限。 */
final class PokerLastCards {
    private PokerLastCards() {}

    static void draw(TableBlockEntity table, Direction front, PokerTabletop scene, DoudizhuView view, long now,
                     PoseStack pose, MultiBufferSource buffers) {
        var board = scene.board();
        if (board.seats().stream().noneMatch(s -> s.count() == 1)) return;
        int self = viewerChair(board, view);
        if (self < 0) return;
        var chairs = LastCardMarker.visibleChairs(table, self);
        var viewer = Vec3.atLowerCornerOf(DoudizhuRenderer.outward(front, self).getNormal());
        for (var seat : board.seats()) {
            if (!chairs.get(seat.chair()) || !"SEATED".equals(seat.presence())
                    && !table.computerChairs().containsKey(seat.chair())) continue;
            var marker = marker(scene, seat, DoudizhuClient.seatedSince(), now);
            if (marker == null) continue;
            var side = Vec3.atLowerCornerOf(DoudizhuRenderer.outward(front, seat.chair()).getNormal());
            var hand = side.scale(DoudizhuRenderer.HAND_DISTANCE).add(.5, 15.0 / 16 + .005, .5);
            marker.draw(hand, side, viewer, PokerSurfaces.HEIGHT * DoudizhuRenderer.FAN_SCALE * .65,
                    pose, buffers);
        }
    }

    static void notices(GuiGraphics g, Font font, DoudizhuView view, PokerTabletop scene, int clearBelow,
                        LastCardNotice.TopCards topCards, long now) {
        if (viewerChair(scene.board(), view) < 0 || view.board().paused()) return;
        int row = 0;
        for (var seat : scene.board().seats()) {
            var marker = marker(scene, seat, DoudizhuClient.seatedSince(), now);
            if (marker == null || !marker.notifying()
                    || !"SEATED".equals(seat.presence()) && seat.managedPlayer().isEmpty()) continue;
            LastCardNotice.draw(g, font, clearBelow, topCards, row++, marker, ScoreSheet.settlementName(seat),
                    seat.id() == view.self(), (x, y, size) -> SeatRing.portrait(g, font, view, seat, x, y, size));
        }
    }

    static int viewerChair(DoudizhuBoard board, DoudizhuView view) {
        if (view.self() < 0 || view.result().isPresent() || !PokerTabletop.sameRound(board, view.board())
                || !playing(board) || !playing(view.board())) return -1;
        for (var seat : board.seats()) {
            if (seat.id() == view.self() && "SEATED".equals(seat.presence())) return seat.chair();
        }
        return -1;
    }

    private static boolean playing(DoudizhuBoard board) {
        return switch (board.phase()) {
            case "LEAD", "FOLLOW", "PLAY_PAUSE" -> true;
            default -> false;
        };
    }

    @Nullable
    static LastCardMarker marker(PokerTabletop scene, DoudizhuBoard.Seat seat, long seatedSince, long now) {
        if (seat.count() != 1) return null;
        long start = scene.lastPlay(seat.id());
        long age = start < 0 || start < seatedSince || scene.board().paused() ? LastCardMarker.STEADY
                : now - start - TableAnimation.PLAY_ARRIVAL_MS;
        return age < 0 ? null : new LastCardMarker(age);
    }
}
