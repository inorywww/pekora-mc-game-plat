package dev.gameplat.common.game.colorcards;

import dev.gameplat.engine.games.colorcards.ColorCardsGame;
import dev.gameplat.engine.games.colorcards.ColorCardsView;
import dev.gameplat.engine.games.colorcards.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.ColorCardsView.Token;
import dev.gameplat.engine.games.colorcards.Presence;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.room.GameRoom.Member;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.LongSupplier;

/**
 * 绑定到单张桌子的四色牌服务端对局会话。
 * 负责驱动引擎操作、超时推进与终局回调，不直接处理网络发包或方块读写。
 */
public final class ColorCardsSession {
    private static final ColorCardsGame.Reply REJECTED = new ColorCardsGame.Reply(false, false);

    private final UUID tableId;
    private final UUID roundId;
    private final ColorCardsGame game;
    private final Map<UUID, String> playerNames;
    private final Runnable onSettled;
    private boolean settled;
    private long announceSeq;
    private UUID announcedPlayer;

    private ColorCardsSession(UUID tableId, ColorCardsGame game, Map<UUID, String> playerNames, Runnable onSettled) {
        this.tableId = Objects.requireNonNull(tableId, "tableId");
        this.game = Objects.requireNonNull(game, "game");
        this.roundId = game.view(null).roundId();
        this.playerNames = Map.copyOf(playerNames);
        this.onSettled = Objects.requireNonNull(onSettled, "onSettled");
    }

    public static ColorCardsSession start(UUID tableId, List<Member> members, Map<UUID, String> names,
                                          long seed, Runnable onSettled) {
        return new ColorCardsSession(tableId, ColorCardsGame.start(members, seed), names, onSettled);
    }

    static ColorCardsSession start(UUID tableId, List<Member> members, Map<UUID, String> names,
                                   RoundRandom random, LongSupplier clockMillis, Runnable onSettled) {
        return new ColorCardsSession(tableId, ColorCardsGame.start(members, random, clockMillis), names, onSettled);
    }

    public UUID tableId() {
        return tableId;
    }

    public UUID roundId() {
        return roundId;
    }

    public boolean isActive() {
        return !settled;
    }

    public boolean isSettled() {
        return settled;
    }

    public boolean hasParticipant(UUID playerId) {
        return playerId != null && playerNames.containsKey(playerId);
    }

    public String playerName(UUID playerId) {
        String name = playerNames.get(playerId);
        return name != null ? name : playerId.toString().substring(0, 8);
    }

    public long announceSeq() {
        return announceSeq;
    }

    public Optional<UUID> announcedPlayer() {
        return Optional.ofNullable(announcedPlayer);
    }

    public ColorCardsView view(UUID viewer) {
        return game.view(viewer);
    }

    public ColorCardsGame.Reply play(UUID actor, Token token, List<String> cardIds) {
        if (settled) return REJECTED;
        var reply = game.play(actor, token, cardIds);
        if (reply.accepted()) finishAction(actor, reply);
        return reply;
    }

    public ColorCardsGame.Reply chooseColor(UUID actor, Token token, CardColor color) {
        if (settled) return REJECTED;
        var reply = game.chooseColor(actor, token, color);
        if (reply.accepted()) finishAction(actor, reply);
        return reply;
    }

    public ColorCardsGame.Reply act(UUID actor, Token token, Action action) {
        if (settled) return REJECTED;
        var reply = game.act(actor, token, action);
        if (reply.accepted()) finishAction(actor, reply);
        return reply;
    }

    private void finishAction(UUID actor, ColorCardsGame.Reply reply) {
        if (reply.announceOne()) {
            announceSeq++;
            announcedPlayer = actor;
        }
        checkSettled();
    }

    public boolean tick() {
        if (settled) return false;
        boolean changed = game.tick();
        if (changed) checkSettled();
        return changed;
    }

    public boolean updatePresence(UUID playerId, Presence state) {
        if (settled) return false;
        return game.updatePresence(playerId, state);
    }

    public boolean resume(UUID playerId) {
        if (settled) return false;
        return game.resume(playerId);
    }

    private void checkSettled() {
        if (!settled && game.view(null).settlement().isPresent()) {
            settled = true;
            onSettled.run();
        }
    }
}
