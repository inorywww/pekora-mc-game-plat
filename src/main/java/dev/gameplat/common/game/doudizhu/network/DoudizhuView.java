package dev.gameplat.common.game.doudizhu.network;

import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Action;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** 本人操作视图。管理或替补确认时 self 为 -1，不附带手牌和结算。 */
public record DoudizhuView(DoudizhuBoard board, int self, List<PokerCard> hand, Set<Action> actions,
                           long window, long revision, boolean canResume, boolean canYield,
                           boolean canClear, List<Integer> replacements, Map<Integer, Integer> points) {}
