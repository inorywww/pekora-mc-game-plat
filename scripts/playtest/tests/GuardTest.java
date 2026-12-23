package playtest;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.net.InetAddress;
import java.nio.file.Path;
import java.util.jar.JarFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

public final class GuardTest {
    public static void main(String[] args) throws Exception {
        try (var jar = new JarFile(Path.of(args[0]).toFile())) {
            for (var name : new String[]{ GameBinding.HOST, GameBinding.TCP }) {
                var data = jar.getInputStream(jar.getJarEntry(name + ".class")).readAllBytes();
                var node = new ClassNode();
                new ClassReader(GameBinding.apply(name, data)).accept(node, 0);
                var method = node.methods.stream().filter(m -> m.name.equals(name.equals(GameBinding.HOST)
                        ? "m_7386_" : "m_9711_")).findFirst().orElseThrow();
                int addresses = 0;
                boolean fixedPort = false;
                for (var op : method.instructions) {
                    if (op instanceof MethodInsnNode m && m.owner.endsWith("/LanServerPinger")) throw new AssertionError();
                    if (op instanceof LdcInsnNode l && l.cst.equals("127.0.0.1")) addresses++;
                    if (op instanceof IntInsnNode i && i.operand == GameBinding.PORT) fixedPort = true;
                }
                if (addresses != 1 || (name.equals(GameBinding.TCP) && !fixedPort)) throw new AssertionError();
                // 用不匹配的合法类名测试不兼容时是否拒绝加载。
                String wrong = name.equals(GameBinding.HOST) ? GameBinding.TCP : GameBinding.HOST;
                var guard = new LocalGameAgent();
                byte[] rejected = guard.transform(null, wrong, null, null, data);
                if (rejected == null || rejected.length != 1) throw new AssertionError();
                if (guard.transform(null, "unrelated", null, null, data) != null) throw new AssertionError();
            }
        }
        testBindPolicy();
        System.out.println("PASS Forge structure, incompatible/unrelated classes and executable address/port guard");
    }

    // 用最小空实现运行实际注入的入口检查，不启动 Netty，也不占用任何端口。
    private static void testBindPolicy() throws Exception {
        var writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        writer.visit(V17, ACC_PUBLIC, GameBinding.TCP, null, "java/lang/Object", null);
        var ctor = writer.visitMethod(ACC_PUBLIC, "<init>", "()V", null, null);
        ctor.visitCode();
        ctor.visitVarInsn(ALOAD, 0);
        ctor.visitMethodInsn(INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        ctor.visitInsn(RETURN);
        ctor.visitMaxs(0, 0);
        ctor.visitEnd();
        var bind = writer.visitMethod(ACC_PUBLIC, "m_9711_", "(Ljava/net/InetAddress;I)V", null, null);
        bind.visitCode();
        bind.visitInsn(RETURN);
        bind.visitMaxs(0, 0);
        bind.visitEnd();
        writer.visitEnd();
        byte[] bytes = GameBinding.apply(GameBinding.TCP, writer.toByteArray());
        var type = new ClassLoader() {
            Class<?> loadFixture() { return defineClass(null, bytes, 0, bytes.length); }
        }.loadFixture();
        var method = type.getMethod("m_9711_", InetAddress.class, int.class);
        var target = type.getConstructor().newInstance();
        var loop = InetAddress.getByName("127.0.0.1");
        method.invoke(target, loop, 25567);
        for (var ip : new String[]{null, "0.0.0.0", "::", "::1", "192.168.7.8", "127.0.0.2", "127.0.0.1"}) {
            try {
                method.invoke(target, ip == null ? null : InetAddress.getByName(ip),
                        "127.0.0.1".equals(ip) ? 25568 : 25567);
                throw new AssertionError("Accepted " + ip);
            } catch (InvocationTargetException ex) {
                if (!(ex.getCause() instanceof IOException)) throw ex;
            }
        }
    }
}
