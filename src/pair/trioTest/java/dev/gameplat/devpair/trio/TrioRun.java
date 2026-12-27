package dev.gameplat.devpair.trio;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;

/** 同机测试进程仅通过标记协调重连与停服节点，游戏操作和状态始终走真实网络。 */
final class TrioRun {
    enum ManagementStep { RESTART, YIELD, CANCEL, LEAVE, OUT_OF_RANGE, TAKE_OVER, RETURN, CLEAR, CHECK }
    static final BlockPos CENTER = new BlockPos(8, 100, 8);
    // 北侧玩家到副桌必须严格小于公共桌面同步半径 8 格。
    static final BlockPos COLORS = CENTER.south(5);
    static final Map<String, Direction> SIDES = Map.of("TableA", Direction.WEST,
            "TableB", Direction.NORTH, "TableC", Direction.EAST);
    static final boolean COLOR_PAIR = Boolean.getBoolean("pekora.trio.colors");
    static final boolean PRACTICE = COLOR_PAIR && Boolean.getBoolean("pekora.trio.practice");
    static final boolean WHEEL_TEST = Boolean.getBoolean("pekora.trio.wheel");
    static final boolean RECOVERY = Boolean.getBoolean("pekora.trio.recovery");
    static final boolean COLOR_TABLE = COLOR_PAIR || WHEEL_TEST || RECOVERY;
    static final boolean FARMERS = Boolean.getBoolean("pekora.trio.farmers");
    static final String ROLE = System.getProperty("pekora.trio.role", "");
    private static final String ID = System.getProperty("pekora.trio.test", "");
    static final boolean LISTEN = COLOR_PAIR && !PRACTICE && ID.endsWith("Listen");
    // 仅 Ui 结尾的转盘用例要求 C 最后启动并置于前台。常规联调不依赖窗口焦点。
    static final boolean MANAGEMENT_UI = WHEEL_TEST && ID.endsWith("Ui") && !Boolean.getBoolean("pekora.trio.wheelViews");
    static final boolean FEEL = WHEEL_TEST && ID.endsWith("Feel") && !Boolean.getBoolean("pekora.trio.wheelViews");
    static final boolean FLIGHT = WHEEL_TEST && ID.endsWith("Flight") && !Boolean.getBoolean("pekora.trio.wheelViews");
    static final boolean EFFECTS = WHEEL_TEST && ID.endsWith("Effects") && !Boolean.getBoolean("pekora.trio.wheelViews");
    static final boolean PENALTY = WHEEL_TEST && ID.endsWith("Penalty") && !Boolean.getBoolean("pekora.trio.wheelViews");
    static final boolean STORM = WHEEL_TEST && ID.endsWith("Storm");
    static final boolean CROWN = WHEEL_TEST && ID.endsWith("Crown") && !Boolean.getBoolean("pekora.trio.wheelViews");
    private static final Path CWD = Path.of("").toAbsolutePath().normalize();
    private static final Path SERVER = CWD.resolve("../../server/automation-" + ID).normalize();
    static final Path WORLD = SERVER.resolve("world");

    private TrioRun() {}

    static void verify() {
        if (!ID.matches("[a-zA-Z0-9_-]{1,32}") || !ROLE.matches("server|a|b|c")
                || !CWD.endsWith(Path.of("run", "trio", ROLE, "automation-" + ID))) {
            throw new IllegalStateException("Not an isolated trio test directory");
        }
        try {
            if (!WORLD.toRealPath().equals(WORLD) || !ID.equals(Files.readString(WORLD.resolve(".pekora-trio-test")))) {
                throw new IllegalStateException("Missing trio world marker");
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static boolean has(String key) {
        return Files.isRegularFile(SERVER.resolve(key));
    }

    static String read(String key) {
        try {
            return Files.readString(SERVER.resolve(key));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static void mark(String key, Object value) {
        try {
            var temporary = Files.createTempFile(SERVER, ".trio-", ".tmp");
            Files.writeString(temporary, value.toString());
            Files.move(temporary, SERVER.resolve(key), StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
