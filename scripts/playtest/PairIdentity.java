import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Set;

/** 两端各自运行。只交换 public.cer，密钥目录留在本机用户私有目录。 */
public final class PairIdentity {
    public static void main(String[] args) throws Exception {
        if (args.length != 2 || !Set.of("TableA", "TableB").contains(args[0])) {
            throw new IllegalArgumentException("PairIdentity.java TableA|TableB NEW_PRIVATE_DIRECTORY");
        }
        Path dir = Path.of(args[1]).toAbsolutePath().normalize();
        if (!dir.getParent().toRealPath().equals(dir.getParent())) {
            throw new IllegalArgumentException("Use a local physical path.");
        }
        if (Files.getFileStore(dir.getParent()).supportsFileAttributeView("posix")) {
            Files.createDirectory(dir, PosixFilePermissions.asFileAttribute(
                    PosixFilePermissions.fromString("rwx------")));
        } else {
            Files.createDirectory(dir);
        }
        byte[] random = new byte[32];
        new SecureRandom().nextBytes(random);
        String password = Base64.getEncoder().encodeToString(random);
        Path keys = dir.resolve("identity.p12");
        String tool = System.getProperty("os.name").startsWith("Windows") ? "keytool.exe" : "keytool";
        var keytool = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", tool).toString(),
                "-genkeypair", "-keystore", keys.toString(), "-storetype", "PKCS12",
                "-storepass:env", "PAIR_PASSWORD", "-alias", "pair", "-keyalg", "EC",
                "-groupname", "secp256r1", "-validity", "3", "-dname", "CN=" + args[0],
                "-ext", "BC=ca:false", "-ext", "KU=digitalSignature",
                "-ext", "EKU=" + (args[0].equals("TableA") ? "serverAuth" : "clientAuth"));
        keytool.environment().put("PAIR_PASSWORD", password);
        if (keytool.inheritIO().start().waitFor() != 0) {
            throw new IllegalStateException("keytool failed");
        }
        Files.writeString(dir.resolve("password"), password);
        var store = KeyStore.getInstance(keys.toFile(), password.toCharArray());
        byte[] cert = store.getCertificate("pair").getEncoded();
        Files.write(dir.resolve("public.cer"), cert);
        System.out.println("public.cer SHA-256 " +
                HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(cert)));
        System.out.println("Public certificate (DER Base64) " + Base64.getEncoder().encodeToString(cert));
    }
}
