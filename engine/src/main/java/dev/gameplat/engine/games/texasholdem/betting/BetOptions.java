package dev.gameplat.engine.games.texasholdem.betting;

import java.util.ArrayList;
import java.util.List;

/** 当前席的金额范围。目标和已付额均按本轮计算，底池含整手已投入的筹码。 */
public record BetOptions(int paid, int balance, int toMatch, int increment, int pot, boolean raiseRight) {
    private static final int MAX_CHIPS = 8_000;

    public enum Kind { MINIMUM, HALF_POT, POT, ALL_IN }

    public record Shortcut(Kind kind, int target) {}

    public record Payment(int target, int cost, int remaining) {}

    public BetOptions {
        // 短大盲时跟齐基准可能高于实际底池。先限住输入，后续快捷额计算不会溢出。
        if (paid < 0 || paid > pot || balance < 0 || (long) pot + balance > MAX_CHIPS
                || toMatch < paid || toMatch > MAX_CHIPS || increment <= 0 || increment > MAX_CHIPS) {
            throw new IllegalArgumentException("Invalid betting amounts");
        }
    }

    public int callCost() {
        return Math.min(toMatch - paid, balance);
    }

    public int minRaiseTo() {
        return toMatch + increment;
    }

    public int allInTo() {
        return paid + balance;
    }

    public boolean canRaise() {
        return raiseRight && allInTo() > toMatch;
    }

    public boolean acceptsRaiseTo(long target) {
        // 不足完整增量时只能押完余额。全下跟注走跟注路径，不能借全下绕过禁加。
        return canRaise() && target <= allInTo() && (target >= minRaiseTo() || target == allInTo());
    }

    public Payment previewCall() {
        int cost = callCost();
        return new Payment(paid + cost, cost, balance - cost);
    }

    public Payment previewRaiseTo(long target) {
        if (!acceptsRaiseTo(target)) throw new IllegalArgumentException("Invalid raise target: " + target);
        int cost = (int) target - paid;
        return new Payment((int) target, cost, balance - cost);
    }

    public List<Shortcut> shortcuts() {
        if (!canRaise()) return List.of();
        var result = new ArrayList<Shortcut>(4);
        int afterCall = pot + callCost();
        addNormal(result, Kind.MINIMUM, minRaiseTo());
        addNormal(result, Kind.HALF_POT, toMatch + afterCall / 2);
        addNormal(result, Kind.POT, toMatch + afterCall);
        result.add(new Shortcut(Kind.ALL_IN, allInTo()));
        return List.copyOf(result);
    }

    private void addNormal(List<Shortcut> result, Kind kind, int target) {
        if (target >= minRaiseTo() && target < allInTo()
                && result.stream().noneMatch(shortcut -> shortcut.target() == target)) {
            result.add(new Shortcut(kind, target));
        }
    }
}
