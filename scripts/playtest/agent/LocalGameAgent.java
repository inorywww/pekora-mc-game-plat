package playtest;

import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.ProtectionDomain;

/** 仅用于有独立标记的 Forge 47.4.20 房主工作目录。 */
public final class LocalGameAgent implements ClassFileTransformer {
    public static void premain(String ignored, Instrumentation instrumentation) throws Exception {
        var cwd = Path.of("").toRealPath();
        var marker = cwd.resolve(".pekora-pair-host");
        if (Files.isSymbolicLink(marker) || !Files.readString(marker).strip().equals("TableA-1.20.1-47.4.20")) {
            throw new IllegalStateException("Not an isolated TableA working copy");
        }
        for (Class<?> type : instrumentation.getAllLoadedClasses()) {
            if (GameBinding.targets(type.getName().replace('.', '/'))) {
                throw new IllegalStateException("Guard must load before Minecraft");
            }
        }
        instrumentation.addTransformer(new LocalGameAgent());
        System.out.println("[PairTest] TableA guard armed");
    }

    @Override
    public byte[] transform(ClassLoader loader, String name, Class<?> type, ProtectionDomain domain, byte[] bytes) {
        if (!GameBinding.targets(name)) return null;
        try {
            byte[] result = GameBinding.apply(name, bytes);
            System.setProperty("pekora.pair." + name.substring(name.lastIndexOf('/') + 1), "guarded");
            System.out.println("[PairTest] guarded " + name);
            return result;
        } catch (Throwable failure) {
            // JVM 会忽略转换器抛出的异常。拒绝定义该类，防止回退到未隔离的开放方式。
            System.err.println("[PairTest] incompatible " + name + " " + failure);
            return new byte[] {0};
        }
    }
}
