import java.io.*;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.ZipFile;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardOpenOption.*;

// 仅依赖 JDK 17。Windows 的运行目录、世界和构建缓存不参与源码更新。
class Sync {
    static final List<String> ROOTS = List.of("src", "docs", "scripts", "gradle",
        "engine/src", "engine/build.gradle", "build.gradle", "settings.gradle",
        "gradle.properties", "gradlew", "gradlew.bat", "Play.cmd");
    static final String MARKER = ".pekora-version";

    static void check(boolean ok, String message) throws IOException {
        if (!ok) throw new IOException(message);
    }

    static boolean managed(String name) {
        // 与发布端一致，根目录允许含中文、空格和点号的非隐藏 Markdown 文件。
        boolean document = name.endsWith(".md") && !name.startsWith(".") && !name.contains("/");
        return ROOTS.contains(name) || document
            || name.matches("(src|docs|scripts|gradle|engine/src)/.+");
    }

    static String hash(Path file) throws Exception {
        var md = MessageDigest.getInstance("SHA-256");
        try (var in = Files.newInputStream(file)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
        }
        return HexFormat.of().formatHex(md.digest());
    }

    static void unpack(Path zip, Path target) throws IOException {
        try (var z = new ZipFile(zip.toFile())) {
            var entries = z.entries();
            long left = 128L * 1024 * 1024;
            while (entries.hasMoreElements()) {
                var e = entries.nextElement();
                String name = e.getName();
                Path out = target.resolve(name).normalize();
                check(!e.isDirectory() && managed(name) && out.startsWith(target)
                    && !name.contains("\\") && !name.contains(":")
                    && !name.contains("/.") && !name.contains("//"), "Invalid path: " + name);
                check(e.getSize() >= 0 && (left -= e.getSize()) >= 0, "Snapshot too large");
                Files.createDirectories(out.getParent());
                try (var in = z.getInputStream(e)) {
                    Files.copy(in, out);
                }
            }
        }
        for (String file : List.of("Play.cmd", "gradlew.bat", "build.gradle",
                "engine/build.gradle", "gradle/wrapper/gradle-wrapper.jar", "src/main/resources/pack.mcmeta"))
            check(Files.isRegularFile(target.resolve(file)), "Missing " + file);
    }

    static Set<String> roots(Path project) throws IOException {
        var result = new TreeSet<>(ROOTS);
        try (var files = Files.list(project)) {
            files.map(p -> p.getFileName().toString()).filter(Sync::managed).forEach(result::add);
        }
        return result;
    }

    // 更新前比较上次安装的文件，拒绝覆盖在试玩副本里修改过的源码。
    static List<String> inventory(Path project) throws Exception {
        var result = new ArrayList<String>();
        for (String name : roots(project)) {
            Path root = project.resolve(name);
            if (!Files.exists(root, NOFOLLOW_LINKS)) continue;
            try (var files = Files.walk(root)) {
                for (Path p : files.sorted().toList()) {
                    check(!Files.isSymbolicLink(p), "Unexpected link: " + p);
                    if (Files.isRegularFile(p))
                        result.add(hash(p) + " " + project.relativize(p));
                }
            }
        }
        return result;
    }

    static void transfer(Path from, Path to, List<Path[]> moves) throws IOException {
        var names = roots(from);
        names.add(MARKER);
        for (String name : names) {
            Path source = from.resolve(name), dest = to.resolve(name);
            if (!Files.exists(source, NOFOLLOW_LINKS)) continue;
            Files.createDirectories(dest.getParent());
            Files.move(source, dest);
            moves.add(new Path[]{source, dest});
        }
    }

    static void install(Path work, Path project, String id) throws Exception {
        Path archive = work.resolve("snapshot.zip");
        check(hash(archive).equals(id), "Incomplete or changed snapshot. Please retry.");
        Path next = Files.createDirectory(work.resolve("next"));
        unpack(archive, next);
        var info = inventory(next);
        info.add(0, id);
        Files.write(next.resolve(MARKER), info, CREATE_NEW);
        if (!Files.exists(project, NOFOLLOW_LINKS)) {
            Files.move(next, project);
            return;
        }
        Path marker = project.resolve(MARKER);
        check(Files.isRegularFile(marker, NOFOLLOW_LINKS) && !Files.exists(project.resolve(".git"))
            && !Files.isSymbolicLink(project) && !Files.isSymbolicLink(project.resolve("engine")),
            "Not a managed play copy: " + project);
        var prev = Files.readAllLines(marker);
        check(!prev.isEmpty() && prev.subList(1, prev.size()).equals(inventory(project)),
            "Local changes detected. Preserve them before syncing.");
        if (prev.equals(info)) return;
        Path old = Files.createDirectory(work.resolve("old"));
        var moves = new ArrayList<Path[]>();
        try {
            transfer(project, old, moves);
            transfer(next, project, moves);
        } catch (IOException failed) {
            Collections.reverse(moves);
            for (Path[] pair : moves) {
                try {
                    Files.move(pair[1], pair[0]);
                } catch (IOException rollback) {
                    failed.addSuppressed(rollback);
                }
            }
            throw failed;
        }
    }

    static void prepareRun(Path project) throws IOException {
        Path run = project.resolve("run");
        Files.createDirectories(run.resolve("pair/server"));
        for (String dir : List.of("client", "pair/a", "pair/b")) {
            Path options = run.resolve(dir).resolve("options.txt");
            Files.createDirectories(options.getParent());
            if (!Files.exists(options)) Files.writeString(options, "lang:zh_cn\n", CREATE_NEW);
        }
    }

    public static void main(String[] args) throws Exception {
        check(Runtime.version().feature() == 17, "Please select JDK 17.");
        Path share = Path.of(args[0]), home = Path.of(args[1]).toAbsolutePath().normalize();
        Path project = home.resolve("game_plat");
        Files.createDirectories(home);
        try (var channel = FileChannel.open(home.resolve("sync.lock"), CREATE, WRITE);
             var lock = channel.tryLock()) {
            check(lock != null, "Sync already running.");
            String id = Files.readString(share.resolve("latest.txt")).strip();
            check(id.matches("[a-f0-9]{64}"), "Invalid snapshot ID");
            Path work = Files.createTempDirectory(home, "sync-");
            try {
                Files.copy(share.resolve("snapshot.zip"), work.resolve("snapshot.zip"));
                install(work, project, id);
                prepareRun(project);
                System.out.println("Ready: " + id.substring(0, 12) + "  " + project);
            } catch (Exception error) {
                // 失败时保留现场，尤其不能删除可能未能回滚的旧源码。
                System.err.println("Sync stopped. Check " + work);
                throw error;
            }
            List<Path> temporary;
            try (var paths = Files.walk(work)) {
                temporary = paths.sorted(Comparator.reverseOrder()).toList();
            }
            for (Path p : temporary) Files.delete(p);
        }
    }
}
