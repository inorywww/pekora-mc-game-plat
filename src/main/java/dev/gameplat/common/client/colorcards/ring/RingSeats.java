package dev.gameplat.common.client.colorcards.ring;

import dev.gameplat.common.client.ring.RingLayout;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatStatus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.OptionalInt;

/** 从圆环底部起顺时针排列。只保留公开席位，不缓存个人手牌或操作。 */
public record RingSeats(List<SeatEntry> clockwise, boolean hasLocalSeat) {
    public RingSeats {
        clockwise = List.copyOf(clockwise);
    }

    RingLayout layout(int width, int height) {
        return RingLayout.arrange(clockwise.stream().map(SeatEntry::seat).toList(), hasLocalSeat,
                RingLayout.Order.CLOCKWISE, width, height);
    }

    /** 分母只含开局席位，已让出的空席仍须有人接替。 */
    String attendance() {
        long seated = clockwise.stream().filter(e -> e.playerId().isPresent()
                && e.status() == SeatStatus.SEATED).count();
        return seated + "/" + clockwise.size();
    }

    public static RingSeats from(ColorCardsSnapshot snapshot) {
        // 服务端已按实际椅位排序。逻辑席号可以不连续，行牌反转也不改变座次。
        var seats = snapshot.seats();
        var personal = snapshot.personal().orElse(null);
        if (personal != null) {
            for (int i = 0; i < seats.size(); i++) {
                if (seats.get(i).seat() == personal.seat()) {
                    var rotated = new ArrayList<>(seats);
                    Collections.rotate(rotated, -i);
                    return new RingSeats(rotated, true);
                }
            }
        }
        // 无本人席位时以桌子正面起的首个参与席为基准，不为缺椅补占位。
        return new RingSeats(seats, false);
    }

    public OptionalInt indexOfSeat(int seat) {
        for (int i = 0; i < clockwise.size(); i++) {
            if (clockwise.get(i).seat() == seat) return OptionalInt.of(i);
        }
        return OptionalInt.empty();
    }
}
