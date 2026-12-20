package dev.gameplat.common.client.colorcards.hand;

import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.rules.PlaySelection;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Decision;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Token;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;

/**
 * 客户端逐张选牌与组合预览状态机。
 * 保留玩家点击顺序；取消中间牌导致组合失效时保留选择但禁用出牌并给出原因；
 * 换回合、换桌或超时切换决策窗口时自动清除失效选择。
 */
public final class HandSelection {
    public record Preview(boolean canSubmit, List<Card> selected, Map<String, Integer> orderMap,
                          Set<String> interactiveIds, Set<String> replacements,
                          PlaySelection.Status status, Optional<Card> finalCard, PlayOutcome outcome) {
        public Preview {
            selected = List.copyOf(selected);
            orderMap = Map.copyOf(orderMap);
            interactiveIds = Set.copyOf(interactiveIds);
            replacements = Set.copyOf(replacements);
        }

        public boolean appendable(String id) {
            return !selected.isEmpty() && interactiveIds.contains(id) && !replacements.contains(id);
        }
    }

    @Nullable private UUID tableId;
    @Nullable private UUID roundId;
    @Nullable private Token token;
    @Nullable private Decision previous;
    private final List<String> selectedIds = new ArrayList<>();

    public boolean hasSelection() {
        return !selectedIds.isEmpty();
    }

    public List<String> selectedIds() {
        return List.copyOf(selectedIds);
    }

    public void clear() {
        selectedIds.clear();
    }

    /** 每次收到新快照或渲染前同步，换桌、换局、决策窗口变动或手牌移除时自动清理失效选择。 */
    public void sync(@Nullable ColorCardsSnapshot snapshot) {
        if (snapshot == null || snapshot.personal().isEmpty() || snapshot.table().isEmpty()) {
            resetContext(null, null, null);
            return;
        }
        var personal = snapshot.personal().get();
        Token next = personal.decision().map(Decision::token).orElse(null);
        if (!snapshot.tableId().equals(tableId) || !snapshot.roundId().equals(roundId)
                || next == null || next.seat() != personal.seat() || !next.equals(token)) {
            resetContext(snapshot.tableId(), snapshot.roundId(), next);
            previous = personal.decision().orElse(null);
            return;
        }
        Set<String> inHand = new HashSet<>();
        for (Card c : personal.hand()) inHand.add(c.id());
        selectedIds.removeIf(id -> !inHand.contains(id));
        var decision = personal.decision().orElseThrow();
        // 仅在合法选项被更正时复核首张。玩家自己撤选留下的无效组合仍可继续编辑。
        if (previous != null && !previous.equals(decision) && !selectedIds.isEmpty()
                && decision.playable().stream().noneMatch(card -> card.id().equals(selectedIds.get(0)))) clear();
        previous = decision;
    }

    private void resetContext(@Nullable UUID tableId, @Nullable UUID roundId, @Nullable Token token) {
        this.tableId = tableId;
        this.roundId = roundId;
        this.token = token;
        previous = null;
        selectedIds.clear();
    }

    /** 可追加时优先保留原选择。先判断取消，失效的组合也能逐张撤回。 */
    public boolean toggle(ColorCardsSnapshot snapshot, Card card) {
        Preview current = evaluate(snapshot);
        if (selectedIds.remove(card.id())) return true;
        if (!current.interactiveIds().contains(card.id())) return false;
        if (current.replacements().contains(card.id())) selectedIds.clear();
        selectedIds.add(card.id());
        return true;
    }

    public Preview evaluate(ColorCardsSnapshot snapshot) {
        sync(snapshot);
        if (snapshot.personal().isEmpty() || snapshot.table().isEmpty()) {
            return emptyPreview();
        }
        var personal = snapshot.personal().get();
        var decisionOpt = personal.decision();
        if (decisionOpt.isEmpty() || decisionOpt.get().token().seat() != personal.seat()
                || !decisionOpt.get().actions().contains(Action.PLAY)) {
            return emptyPreview();
        }
        Decision decision = decisionOpt.get();
        Map<String, Card> byId = new HashMap<>();
        for (Card c : personal.hand()) byId.put(c.id(), c);

        List<Card> selected = new ArrayList<>(selectedIds.size());
        Map<String, Integer> orderMap = new LinkedHashMap<>();
        for (String id : selectedIds) {
            Card c = byId.get(id);
            if (c != null) {
                selected.add(c);
                orderMap.put(id, selected.size());
            }
        }

        Set<String> playable = new HashSet<>();
        for (Card c : decision.playable()) {
            if (byId.containsKey(c.id())) playable.add(c.id());
        }
        if (!decision.combinationsAllowed()) {
            boolean canSubmit = selected.size() == 1 && playable.contains(selected.get(0).id());
            PlaySelection.Status status = selected.isEmpty() ? PlaySelection.Status.EMPTY
                    : canSubmit ? PlaySelection.Status.SINGLE : PlaySelection.Status.FIRST_MISMATCH;
            var outcome = PlayOutcome.predict(personal.hand(), selected, canSubmit);
            playable.removeAll(selectedIds);
            // 双人反转奖励也能打同色清空，自动带走的数字牌不能替换清空牌。
            playable.removeAll(outcome.automatic());
            return new Preview(canSubmit, selected, orderMap, playable, selected.isEmpty() ? Set.of() : playable, status,
                    canSubmit ? Optional.of(selected.get(0)) : Optional.empty(), outcome);
        }

        var table = snapshot.table().get();
        PlaySelection eval = PlaySelection.evaluate(table.top(), table.colors(),
                table.lightningPower() > 0, personal.hand(), selected);
        Set<String> interactive = new HashSet<>();
        for (Card c : eval.candidates()) interactive.add(c.id());
        // 首牌必须能单出。后续牌可跨色同点，不能再按单出条件过滤。
        if (selected.isEmpty()) interactive.retainAll(playable);
        var outcome = PlayOutcome.predict(personal.hand(), selected, eval.canSubmit());
        Set<String> replacements = Set.of();
        if (selected.size() == 1) {
            playable.removeAll(selectedIds);
            playable.removeAll(interactive);
            playable.removeAll(outcome.automatic());
            replacements = playable;
            interactive.addAll(replacements);
        }
        return new Preview(eval.canSubmit(), selected, orderMap, interactive, replacements,
                eval.status(), eval.finalCard(), outcome);
    }

    private static Preview emptyPreview() {
        return new Preview(false, List.of(), Map.of(), Set.of(), Set.of(),
                PlaySelection.Status.EMPTY, Optional.empty(), PlayOutcome.NONE);
    }
}
