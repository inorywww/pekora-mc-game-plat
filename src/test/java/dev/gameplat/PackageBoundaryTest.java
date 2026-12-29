package dev.gameplat;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.Assert.*;

public class PackageBoundaryTest {
    @Test
    public void nonClientClassesDoNotReferenceClientPackages() throws IOException {
        List<Path> roots = List.of(
                Path.of(System.getProperty("gameplat.mainClasses", "build/classes/java/main")),
                Path.of(System.getProperty("gameplat.engineClasses", "engine/build/classes/java/main")));
        int checked = 0;
        for (Path root : roots) {
            assertTrue("缺少编译输出：" + root, Files.isDirectory(root));
            try (var stream = Files.walk(root)) {
                for (Path file : stream.filter(p -> p.toString().endsWith(".class")).toList()) {
                    String rel = root.relativize(file).toString().replace('\\', '/');
                    // 网络路由也必须能单独加载，只有标明客户端职责的包可以引用界面。
                    if (rel.startsWith("dev/gameplat/common/client/")
                            || rel.startsWith("dev/gameplat/forge/client/")) {
                        continue;
                    }
                    checked++;
                    String ascii = new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1);
                    if (rel.startsWith("dev/gameplat/engine/")) {
                        assertFalse("引擎引用了平台代码：" + rel, ascii.contains("net/minecraft/")
                                || ascii.contains("net/minecraftforge/") || ascii.contains("dev/gameplat/common/")
                                || ascii.contains("dev/gameplat/forge/"));
                    }
                    assertFalse("非客户端类不得引用 net.minecraft.client: " + rel,
                            ascii.contains("net/minecraft/client/"));
                    assertFalse("非客户端类不得引用 common.client: " + rel,
                            ascii.contains("dev/gameplat/common/client/"));
                    assertFalse("非客户端类不得引用 forge.client: " + rel,
                            ascii.contains("dev/gameplat/forge/client/"));
                }
            }
        }
        assertTrue("应至少核查 50 个服务端与引擎类，实际=" + checked, checked >= 50);
    }
}
