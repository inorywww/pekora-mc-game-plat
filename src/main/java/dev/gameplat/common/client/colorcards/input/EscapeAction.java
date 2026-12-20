package dev.gameplat.common.client.colorcards.input;

public enum EscapeAction {
    CANCEL_MANAGE, CLOSE_SETTLEMENT, EXIT_SPECTATING, CLEAR_SELECTION, COLLAPSE;

    public static EscapeAction resolve(boolean confirming, boolean settled, boolean spectator, boolean selected) {
        if (confirming) return CANCEL_MANAGE;
        if (settled) return CLOSE_SETTLEMENT;
        if (spectator) return EXIT_SPECTATING;
        return selected ? CLEAR_SELECTION : COLLAPSE;
    }
}
