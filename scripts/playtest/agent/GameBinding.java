package playtest;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.*;

import java.util.List;

import static org.objectweb.asm.Opcodes.*;

/** 只改监听和公告。离线模式由测试实例已有的 LAN Server Properties 负责。 */
final class GameBinding {
    static final String HOST = "net/minecraft/client/server/IntegratedServer";
    static final String TCP = "net/minecraft/server/network/ServerConnectionListener";
    private static final String PINGER = "net/minecraft/client/server/LanServerPinger";
    private static final String BIND = "(Ljava/net/InetAddress;I)V";
    static final int PORT = 25567;

    static boolean targets(String name) {
        return HOST.equals(name) || TCP.equals(name);
    }

    static byte[] apply(String name, byte[] bytes) {
        var node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        require(node.name.equals(name) && targets(name));
        if (name.equals(HOST)) {
            patchPublication(method(node, "m_7386_", "(Lnet/minecraft/world/level/GameType;ZI)Z"));
        } else {
            restrictListener(method(node, "m_9711_", BIND));
        }
        var writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static void require(boolean ok) {
        if (!ok) throw new IllegalStateException("Expected Forge 47.4.20 publication path");
    }

    private static MethodNode method(ClassNode type, String name, String desc) {
        List<MethodNode> matches = type.methods.stream()
                .filter(m -> m.name.equals(name) && m.desc.equals(desc)).toList();
        require(matches.size() == 1);
        return matches.get(0);
    }

    private static InsnList loopback() {
        var code = new InsnList();
        code.add(new LdcInsnNode("127.0.0.1"));
        code.add(new MethodInsnNode(INVOKESTATIC, "java/net/InetAddress", "getByName",
                "(Ljava/lang/String;)Ljava/net/InetAddress;", false));
        return code;
    }

    private static void patchPublication(MethodNode publish) {
        var code = publish.instructions;
        int binds = 0, announcements = 0;
        for (var insn : code.toArray()) {
            if (insn instanceof MethodInsnNode call && call.owner.equals(TCP)
                    && call.name.equals("m_9711_") && call.desc.equals(BIND)) {
                var port = call.getPrevious();
                require(port instanceof VarInsnNode v && v.getOpcode() == ILOAD && v.var == 3);
                var address = port.getPrevious();
                if (address.getOpcode() == CHECKCAST) address = address.getPrevious();
                require(address.getOpcode() == ACONST_NULL);
                code.insertBefore(address, loopback());
                code.remove(address);
                binds++;
            }
            if (insn instanceof TypeInsnNode type && type.getOpcode() == NEW && type.desc.equals(PINGER)) {
                removeAnnouncement(code, insn.getPrevious());
                announcements++;
            }
        }
        require(binds == 1 && announcements == 1);
        for (var insn : code) {
            require(!(insn instanceof MethodInsnNode call && call.owner.equals(PINGER)));
        }
    }

    private static void removeAnnouncement(InsnList code, AbstractInsnNode first) {
        // 连同构造器移除，避免只跳过 start() 仍创建 UDP socket。保留调试标签。
        int[] pattern = {ALOAD, NEW, DUP, ALOAD, INVOKEVIRTUAL, ILOAD, INVOKEDYNAMIC,
                INVOKESPECIAL, PUTFIELD, ALOAD, GETFIELD, INVOKEVIRTUAL};
        var current = first;
        for (int i = 0; i < pattern.length; i++) {
            while (current instanceof LabelNode || current instanceof LineNumberNode) current = current.getNext();
            require(current != null && current.getOpcode() == pattern[i]);
            if (i == 7 || i == 11) {
                require(current instanceof MethodInsnNode m && m.owner.equals(PINGER)
                        && m.name.equals(i == 7 ? "<init>" : "start"));
            }
            if (i == 8 || i == 10) {
                require(current instanceof FieldInsnNode f && f.owner.equals(HOST) && f.name.equals("f_120018_"));
            }
            var next = current.getNext();
            code.remove(current);
            current = next;
        }
    }

    private static void restrictListener(MethodNode bind) {
        // 在真正绑定前独立复核。其他模组绕过发布界面也不能传空地址或其他端口。
        var check = loopback();
        var reject = new LabelNode();
        var accept = new LabelNode();
        check.add(new VarInsnNode(ALOAD, 1));
        check.add(new MethodInsnNode(INVOKEVIRTUAL, "java/net/InetAddress", "equals", "(Ljava/lang/Object;)Z", false));
        check.add(new JumpInsnNode(IFEQ, reject));
        check.add(new VarInsnNode(ILOAD, 2));
        check.add(new IntInsnNode(SIPUSH, PORT));
        check.add(new JumpInsnNode(IF_ICMPEQ, accept));
        check.add(reject);
        check.add(new FrameNode(F_SAME, 0, null, 0, null));
        check.add(new TypeInsnNode(NEW, "java/io/IOException"));
        check.add(new InsnNode(DUP));
        check.add(new LdcInsnNode("PairTest requires 127.0.0.1:" + PORT));
        check.add(new MethodInsnNode(INVOKESPECIAL, "java/io/IOException", "<init>", "(Ljava/lang/String;)V", false));
        check.add(new InsnNode(ATHROW));
        check.add(accept);
        check.add(new FrameNode(F_SAME, 0, null, 0, null));
        bind.instructions.insert(check);
    }
}
