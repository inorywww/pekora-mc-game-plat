package dev.gameplat.engine.games.colorcards.event;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.view.Settlement;

import java.util.List;
import java.util.OptionalInt;

/** 一次服务端操作的公开事件，包含连带触发的其他席位动作，按结算顺序保存。 */
public record PublicAction(List<Event> events) {
    public PublicAction {
        events = List.copyOf(events);
        // 即使调用方绕过泛型，也不允许把原始牌或私有视图混入事件列表。
        for (Object event : events) {
            if (!(event instanceof Event)) throw new IllegalArgumentException("Not a public event");
        }
    }

    public sealed interface Event permits Played, Drew, Recycled, Cleared, AnnouncedOne, CardEffect,
            LightningEffect, RoundEnded {}

    // 每张公开打出的牌对应一项。这里只表示原始牌面，指定色由后续选色动作表达。
    public record Played(int seat, CardColor color, CardKind kind, int number) implements Event {
        public Played {
            validateSeat(seat);
            Card.validateFace(color, kind, number);
        }

        public static Played fromRevealed(int seat, Card revealed) {
            return new Played(seat, revealed.color(), revealed.kind(), revealed.number());
        }
    }

    public record Drew(int seat, int count) implements Event {
        public Drew {
            validateSeat(seat);
            if (count <= 0) throw new IllegalArgumentException("Expected a positive draw count");
        }
    }

    /** 实际洗回摸牌堆的张数，不含桌面顶牌、场上闪电或结算中的牌。 */
    public record Recycled(int count) implements Event {
        public Recycled {
            if (count <= 0) throw new IllegalArgumentException("Expected a positive recycle count");
        }
    }

    /** 总减牌数包含清空牌本身，附带弃掉的数字牌不生成 Played。 */
    public record Cleared(int seat, int totalRemoved) implements Event {
        public Cleared {
            validateSeat(seat);
            if (totalRemoved <= 0) throw new IllegalArgumentException("Expected a positive removal count");
        }
    }

    public record AnnouncedOne(int seat) implements Event {
        public AnnouncedOne {
            validateSeat(seat);
        }
    }

    /** 仅用于终局表现，空赢家表示平局。正式战绩仍由 Settlement 按对局 ID 结算。 */
    public record RoundEnded(OptionalInt winner) implements Event {
        public RoundEnded {
            winner.ifPresent(PublicAction::validateSeat);
        }
    }

    public static void validateSeat(int seat) {
        // 逻辑席位不等于桌边的 0～3 号椅位。
        if (seat < 0) throw new IllegalArgumentException("Invalid seat");
    }
}
