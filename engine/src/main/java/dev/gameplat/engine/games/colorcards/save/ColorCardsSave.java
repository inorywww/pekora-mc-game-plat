package dev.gameplat.engine.games.colorcards.save;

import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

/**
 * 纯 Java 版本的四色牌持久化快照，不依赖 NBT 或 Minecraft 类型。
 * 所有牌面均以稳定卡片副本 ID 保存，恢复后默认处于全员离线暂停状态。
 */
public record ColorCardsSave(
        int formatVersion,
        UUID roundId,
        List<SeatState> seats,
        Map<UUID, Integer> seatHistory,
        List<String> stock,
        List<String> discards,
        String topCard,
        Optional<String> lightningCard,
        CardColor currentColor,
        CardColor lightningColor,
        long turnNumber,
        int actingSeat,
        boolean turnSkipped,
        boolean clockwise,
        boolean bonus,
        int penaltyAmount,
        int lightningPower,
        boolean lightningHit,
        Optional<PendingWild> pendingWild,
        Optional<String> drawnChoice,
        long decisionSequence,
        Optional<OpenDecision> openDecision,
        long shuffleSeed,
        long lightningSeed,
        long colorChoiceSeed,
        boolean stalemate,
        OptionalInt winner
) {
    public static final int FORMAT_VERSION = 2;

    // 显式按版本解码。丢失两张牌的新版快照也必须按坏档处理。
    public static StandardDeck deckForVersion(int version) throws SnapshotException {
        return switch (version) {
            case 1 -> StandardDeck.LEGACY;
            case FORMAT_VERSION -> StandardDeck.CURRENT;
            default -> throw new SnapshotException(SnapshotException.Reason.UNSUPPORTED_VERSION,
                    "Unsupported snapshot format version: " + version);
        };
    }

    public static int versionForDeck(StandardDeck deck) {
        return switch (deck) {
            case LEGACY -> 1;
            case CURRENT -> FORMAT_VERSION;
        };
    }

    public record SeatState(int seat, Optional<UUID> operator, List<String> hand) {
        public SeatState {
            hand = hand == null ? List.of() : List.copyOf(hand);
            operator = operator == null ? Optional.empty() : operator;
        }
    }

    public record PendingWild(int seat, String cardId) {}

    public record OpenDecision(long number, int seat, String timeoutKind,
                               long elapsedMillis, long limitMillis, long durationMillis, int blocked) {
        public OpenDecision(long number, int seat, String timeoutKind, long elapsedMillis,
                            long limitMillis, long durationMillis) {
            this(number, seat, timeoutKind, elapsedMillis, limitMillis, durationMillis, 0);
        }
    }

    public ColorCardsSave {
        seats = seats == null ? List.of() : List.copyOf(seats);
        seatHistory = seatHistory == null ? Map.of() : Map.copyOf(seatHistory);
        stock = stock == null ? List.of() : List.copyOf(stock);
        discards = discards == null ? List.of() : List.copyOf(discards);
        lightningCard = lightningCard == null ? Optional.empty() : lightningCard;
        pendingWild = pendingWild == null ? Optional.empty() : pendingWild;
        drawnChoice = drawnChoice == null ? Optional.empty() : drawnChoice;
        openDecision = openDecision == null ? Optional.empty() : openDecision;
        winner = winner == null ? OptionalInt.empty() : winner;
    }
}
