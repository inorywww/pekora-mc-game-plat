import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;
import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;
import static java.nio.file.StandardOpenOption.CREATE_NEW;

// JDK 17 单文件程序。仅准备测试位置，不复制玩家存档或修改游戏安装。
class Candidate {
    private static final String MARKER = "pekora-stage7-v1";

    private static void check(boolean condition, String message) throws IOException {
        if (!condition) throw new IOException(message);
    }

    // 每次只创建一级，拒绝已有链接、目录联接以及被重定向的上级目录。
    private static Path directory(Path parent, String name) throws IOException {
        Path child = parent.resolve(name);
        if (!Files.exists(child, NOFOLLOW_LINKS)) Files.createDirectory(child);
        check(Files.isDirectory(child, NOFOLLOW_LINKS) && child.toRealPath().equals(child),
                "Not an isolated directory: " + child);
        return child;
    }

    private static Path prepare(boolean mac) throws IOException {
        Path base;
        if (mac) {
            Path project = Path.of("").toRealPath();
            check(Files.isRegularFile(project.resolve("scripts/lan/candidate/Candidate.java")),
                    "Run from the project root");
            base = directory(project, "run");
        } else {
            String local = System.getenv("LOCALAPPDATA");
            check(local != null && !local.isBlank() && Path.of(local).isAbsolute(),
                    "Missing LOCALAPPDATA");
            base = directory(Path.of(local).toRealPath(), "PekoraPlay");
        }
        Path root = base.resolve("phase7");
        boolean fresh = !Files.exists(root, NOFOLLOW_LINKS);
        directory(base, "phase7");
        Path marker = root.resolve(".pekora-stage7");
        if (fresh) Files.writeString(marker, MARKER, CREATE_NEW);
        check(Files.isRegularFile(marker, NOFOLLOW_LINKS) && Files.readString(marker).equals(MARKER),
                "Not a managed test directory: " + root);
        Path clean = directory(root, "clean");
        for (String name : List.of("client-a", "client-b")) {
            Path client = directory(clean, name);
            directory(client, "saves");
            Path options = client.resolve("options.txt");
            if (!Files.exists(options, NOFOLLOW_LINKS)) Files.writeString(options, "lang:zh_cn\n", CREATE_NEW);
            check(Files.isRegularFile(options, NOFOLLOW_LINKS), "Invalid options file: " + options);
        }
        for (String name : List.of("server17", "server21")) {
            directory(directory(clean, name), "world");
        }
        // 只预留隔离实例位置，整合包沿用玩家原设置，复制和加载留到第三组。
        Path pack = directory(root, "pack");
        for (String name : List.of("control", "test")) directory(directory(pack, name), "saves");
        System.out.println("Test root: " + root);
        return root;
    }

    private record Artifact(String name, long size, String sha, String metadata) {
        static Artifact read(Path folder, String sha) throws IOException {
            Path file = folder.resolve("artifact.properties");
            check(Files.isRegularFile(file, NOFOLLOW_LINKS) && Files.size(file) < 2048,
                    "Missing or invalid metadata");
            String metadata = Files.readString(file, StandardCharsets.US_ASCII);
            List<String> lines = metadata.lines().toList();
            check(lines.size() == 7 && lines.get(0).equals("format=pekora-candidate-v1")
                    && lines.get(1).matches("file=[a-z][a-z0-9_]*-[0-9][A-Za-z0-9._+-]*\\.jar")
                    && lines.get(2).matches("size=[1-9][0-9]{0,17}")
                    && lines.get(3).equals("sha256=" + sha)
                    && lines.get(4).matches("commit=[0-9a-f]{40}")
                    && lines.get(5).matches("build_inputs=(clean|modified)")
                    && lines.get(6).matches("workspace=(clean|modified)"), "Invalid metadata");
            return new Artifact(lines.get(1).substring(5), Long.parseLong(lines.get(2).substring(5)),
                    sha, metadata);
        }

        void verify(Path jar) throws Exception {
            check(Files.isRegularFile(jar, NOFOLLOW_LINKS) && Files.size(jar) == size,
                    "Invalid JAR or size: " + jar);
            var digest = MessageDigest.getInstance("SHA-256");
            try (var in = Files.newInputStream(jar)) {
                byte[] buffer = new byte[65536];
                int count;
                while ((count = in.read(buffer)) != -1) digest.update(buffer, 0, count);
            }
            check(HexFormat.of().formatHex(digest.digest()).equals(sha), "SHA-256 mismatch: " + jar);
        }
    }

    private static String current(Path share) throws IOException {
        Path pointer = share.resolve("latest.txt");
        check(Files.isRegularFile(pointer, NOFOLLOW_LINKS) && Files.size(pointer) <= 66,
                "Invalid version pointer");
        String id = Files.readString(pointer, StandardCharsets.US_ASCII).strip();
        check(id.matches("[0-9a-f]{64}"), "Invalid version pointer");
        return id;
    }

    private static void windowsHash(Path jar, String expected) throws Exception {
        if (!System.getProperty("os.name").startsWith("Windows")) return;
        // 通过环境变量传路径，避免空格、中文或引号变成 PowerShell 命令。
        var command = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive",
                "-Command", "$ErrorActionPreference = 'Stop'; "
                + "(Get-FileHash -LiteralPath $env:PEKORA_RECEIVED_JAR -Algorithm SHA256).Hash");
        command.environment().put("PEKORA_RECEIVED_JAR", jar.toString());
        var process = command.redirectErrorStream(true).start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.US_ASCII).strip();
        check(process.waitFor() == 0 && expected.equalsIgnoreCase(output), "Get-FileHash failed");
        System.out.println("Get-FileHash: " + output);
    }

    private static void receive(Path share, Path root) throws Exception {
        String sha = current(share);
        Path source = share.resolve(sha);
        check(Files.isDirectory(source, NOFOLLOW_LINKS), "Missing candidate directory");
        Artifact artifact = Artifact.read(source, sha);
        Path jar = source.resolve(artifact.name());
        artifact.verify(jar);
        Path versions = directory(root, "received");
        Path version = versions.resolve(sha);
        Path pointer = versions.resolve("latest.txt");
        if (Files.exists(pointer, NOFOLLOW_LINKS)) current(versions);

        // 每版使用独立目录。校验不通过时，保留已有文件和上一次成功的指针。
        Path temp = Files.createTempDirectory(versions, ".incoming-");
        Path stage = temp.resolve(sha);
        try {
            boolean repeat = Files.exists(version, NOFOLLOW_LINKS);
            if (repeat) {
                directory(versions, sha);
                check(artifact.equals(Artifact.read(version, sha)), "Local metadata changed");
            } else {
                Files.createDirectory(stage);
                Files.copy(jar, stage.resolve(artifact.name()));
                Files.writeString(stage.resolve("artifact.properties"), artifact.metadata(), CREATE_NEW);
            }
            Path local = (repeat ? version : stage).resolve(artifact.name());
            artifact.verify(local);
            windowsHash(local, sha);
            check(current(share).equals(sha), "Candidate changed during transfer. Please retry.");
            if (!repeat) Files.move(stage, version);
            Path next = Files.writeString(temp.resolve("latest.txt"), sha + "\n", CREATE_NEW);
            Files.move(next, pointer, ATOMIC_MOVE, REPLACE_EXISTING);
            System.out.println((repeat ? "Already verified: " : "Received: ") + version.resolve(artifact.name()));
            System.out.println("SHA-256: " + sha);
        } finally {
            Files.deleteIfExists(stage.resolve(artifact.name()));
            Files.deleteIfExists(stage.resolve("artifact.properties"));
            Files.deleteIfExists(stage);
            Files.deleteIfExists(temp.resolve("latest.txt"));
            Files.deleteIfExists(temp);
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 2 && args[0].equals("receive")) {
            receive(Path.of(args[1]).toAbsolutePath().normalize(), prepare(false));
        } else {
            check(args.length == 1 && (args[0].equals("prepare") || args[0].equals("prepare-mac")),
                    "Usage: Candidate prepare | prepare-mac | receive <share>");
            prepare(args[0].equals("prepare-mac"));
        }
    }
}
