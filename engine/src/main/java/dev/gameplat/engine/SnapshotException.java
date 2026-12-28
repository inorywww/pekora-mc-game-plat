package dev.gameplat.engine;

/** 无法加载对局快照时抛出，调用方必须保留原始存档并提示原因，不得静默覆盖。 */
public final class SnapshotException extends Exception {
    public enum Reason { UNSUPPORTED_VERSION, CORRUPTED }

    private final Reason reason;

    public SnapshotException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
