package dev.gameplat.common.client.colorcards.hand;

import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.rules.PlaySelection;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Decision;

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
                          Set<String> interactiveIds, PlaySelection.Status status, Optional<Card> finalCard) {
        public Preview {
            selected = List.copyOf(selected);
            orderMap = Map.copyOf(orderMap);
            interactiveIds = Set.copyOf(interactiveIds);
        }
    }

    @Nullable private UUID tableId;
    @Nullable private UUID roundId;
    private long decisionNumber = -1L;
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
            resetContext(null, null, -1L);
            return;
        }
        var personal = snapshot.personal().get();
        long nextNumber = personal.decision().map(d -> d.token().number()).orElse(-1L);
        if (!snapshot.tableId().equals(tableId) || !snapshot.roundId().equals(roundId)
                || nextNumber != decisionNumber) {
            resetContext(snapshot.tableId(), snapshot.roundId(), nextNumber);
            return;
        }
        if (nextNumber < 0) {
            selectedIds.clear();
            return;
        }
        Set<String> inHand = new HashSet<>();
        for (Card c : personal.hand()) inHand.add(c.id());
        selectedIds.removeIf(id -> !inHand.contains(id));
    }

    private void resetContext(@Nullable UUID tableId, @Nullable UUID roundId, long decisionNumber) {
        this.tableId = tableId;
        this.roundId = roundId;
        this.decisionNumber = decisionNumber;
        selectedIds.clear();
    }

    /** 单击手牌：已选则取消（后续序号前移），未选且为合法候选则加入；非组合阶段单选自动切换。 */
    public boolean toggle(ColorCardsSnapshot snapshot, Card card) {
        sync(snapshot);
        if (snapshot.personal().isEmpty() || snapshot.table().isEmpty()) return false;
        var decisionOpt = snapshot.personal().get().decision();
        if (decisionOpt.isEmpty() || !decisionOpt.get().actions().contains(Action.PLAY)) return false;

        if (selectedIds.remove(card.id())) return true;

        var decision = decisionOpt.get();
        if (!decision.combinationsAllowed()) {
            boolean legalSingle = decision.playable().stream().anyMatch(c -> c.id().equals(card.id()));
            if (!legalSingle) return false;
            selectedIds.clear();
            selectedIds.add(card.id());
            return true;
        }

        Preview current = evaluate(snapshot);
        if (!current.interactiveIds().contains(card.id())) return false;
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
        if (decisionOpt.isEmpty() || !decisionOpt.get().actions().contains(Action.PLAY)) {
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

        if (!decision.combinationsAllowed()) {
            Set<String> playable = new HashSet<>();
            for (Card c : decision.playable()) playable.add(c.id());
            boolean canSubmit = selected.size() == 1 && playable.contains(selected.get(0).id());
            PlaySelection.Status status = selected.isEmpty() ? PlaySelection.Status.EMPTY
                    : canSubmit ? PlaySelection.Status.SINGLE : PlaySelection.Status.FIRST_MISMATCH;
            return new Preview(canSubmit, selected, orderMap, playable, status,
                    canSubmit ? Optional.of(selected.get(0)) : Optional.empty());
        }

        var table = snapshot.table().get();
        PlaySelection eval = PlaySelection.evaluate(table.top(), table.colors(),
                table.lightningPower() > 0, personal.hand(), selected);
        Set<String> interactive = new HashSet<>();
        for (Card c : eval.candidates()) interactive.add(c.id());
        return new Preview(eval.canSubmit(), selected, orderMap, interactive, eval.status(), eval.finalCard());
    }

    private static Preview emptyPreview() {
        return new Preview(false, List.of(), Map.of(), Set.of(), PlaySelection.Status.EMPTY, Optional.empty());
    }
}
