import javax.net.ssl.*;
import javax.security.auth.x500.X500Principal;
import java.io.*;
import java.net.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.Arrays;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/** 仅用于阶段 7 的 TableA / TableB。没有通用转发目标或明文网络模式。 */
public final class PairLink {
    static final int GAME = 25567, LINK = 25568, REHEARSAL = 25569;
    static final int HANDSHAKE_MS = 8000, IDLE_MS = 90000;
    private static final String TLS = "TLSv1.3";
    private static final String[] PROTOCOLS = {TLS};
    private static final int READY = 1;
    final SSLContext context;
    private final X509Certificate own, peer;
    private final boolean host;
    private final InetAddress local, remote;
    private final Semaphore slots = new Semaphore(4);
    private final InetSocketAddress listen;
    private final InetSocketAddress target;

    static InetAddress privateIp(String value) throws IOException {
        if (!value.matches("(?:[0-9]{1,3}\\.){3}[0-9]{1,3}")) throw new IllegalArgumentException("IPv4 required");
        InetAddress ip = InetAddress.getByName(value);
        if (!ip.isSiteLocalAddress() || !ip.getHostAddress().equals(value)) {
            throw new IllegalArgumentException("Only private IPv4 addresses are allowed");
        }
        return ip;
    }

    PairLink(String... args) throws Exception {
        if (args.length < 3) throw new IllegalArgumentException("host|guest DIR PEER.cer MAC_IP WINDOWS_IP");
        boolean test = args[0].startsWith("test-");
        host = switch (args[0]) {
            case "host", "test-host" -> true;
            case "guest", "test-guest" -> false;
            default -> throw new IllegalArgumentException("Invalid role");
        };
        if (args.length != (test ? 3 : 5)) throw new IllegalArgumentException("Wrong argument count");
        InetAddress loop = InetAddress.getByName("127.0.0.1");
        local = test ? loop : privateIp(args[host ? 3 : 4]);
        remote = test ? loop : privateIp(args[host ? 4 : 3]);
        if (!test && (NetworkInterface.getByInetAddress(local) == null ||
                NetworkInterface.getByInetAddress(remote) != null)) {
            throw new IllegalArgumentException("Specify separate local and peer devices");
        }
        listen = host ? new InetSocketAddress(local, LINK) : new InetSocketAddress(loop, test ? REHEARSAL : GAME);
        target = host ? new InetSocketAddress(loop, GAME) : new InetSocketAddress(remote, LINK);

        Path dir = Path.of(args[1]);
        char[] password = Files.readString(dir.resolve("password")).toCharArray();
        var managers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        try {
            var keys = KeyStore.getInstance(dir.resolve("identity.p12").toFile(), password);
            own = (X509Certificate) keys.getCertificate("pair");
            managers.init(keys, password);
        } finally {
            Arrays.fill(password, '\0');
        }
        try (var input = Files.newInputStream(Path.of(args[2]))) {
            peer = (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(input);
        }
        checkRole(own, host);
        checkRole(peer, !host);
        // 信任库仅包含经另一台设备核对过指纹的那张证书，不引入系统根证书。
        var trust = KeyStore.getInstance("PKCS12");
        trust.load(null, null);
        trust.setCertificateEntry("peer", peer);
        var tm = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tm.init(trust);
        context = SSLContext.getInstance(TLS);
        context.init(managers.getKeyManagers(), tm.getTrustManagers(), null);
    }

    private static void checkRole(X509Certificate cert, boolean server) throws Exception {
        cert.checkValidity();
        String name = server ? "TableA" : "TableB";
        String usage = "1.3.6.1.5.5.7.3." + (server ? "1" : "2");
        if (!cert.getSubjectX500Principal().equals(new X500Principal("CN=" + name))
                || cert.getBasicConstraints() >= 0 || cert.getExtendedKeyUsage() == null
                || !cert.getExtendedKeyUsage().contains(usage)) {
            throw new IllegalArgumentException("Expected " + name + " certificate");
        }
    }

    void authenticate(SSLSocket tls) throws Exception {
        tls.setEnabledProtocols(PROTOCOLS);
        tls.setSoTimeout(HANDSHAKE_MS);
        tls.startHandshake();
        own.checkValidity();
        peer.checkValidity();
        if (!peer.equals(tls.getSession().getPeerCertificates()[0])) {
            throw new SSLPeerUnverifiedException("Unexpected peer");
        }
    }

    private void serve(Socket incoming) {
        try (incoming) {
            if (host) {
                SSLSocket tls = (SSLSocket) incoming;
                authenticate(tls);
                // 只有双向认证成功后才接触集成服。
                try (var game = new Socket()) {
                    game.connect(target, HANDSHAKE_MS);
                    tls.getOutputStream().write(READY);
                    bridge(game, tls);
                }
            } else {
                try (var tls = (SSLSocket) context.getSocketFactory().createSocket()) {
                    tls.bind(new InetSocketAddress(local, 0));
                    tls.connect(target, HANDSHAKE_MS);
                    authenticate(tls);
                    if (tls.getInputStream().read() != READY) throw new IOException("Game unavailable");
                    bridge(incoming, tls);
                }
            }
        } catch (Exception failure) {
            System.err.println("Connection ended: " + failure.getClass().getSimpleName());
        } finally {
            slots.release();
        }
    }

    static void bridge(Socket game, SSLSocket tls) throws IOException, InterruptedException {
        for (Socket s : new Socket[]{game, tls}) {
            s.setTcpNoDelay(true);
            s.setSoTimeout(IDLE_MS);
        }
        System.out.println("PAIRED " + tls.getSession().getProtocol());
        Thread outbound = daemon(() -> copy(game, tls));
        copy(tls, game);
        outbound.join(2000);
    }

    private static void copy(Socket from, Socket to) {
        try {
            from.getInputStream().transferTo(to.getOutputStream());
            to.shutdownOutput();
        } catch (IOException lost) {
            try { from.close(); } catch (IOException ignored) {}
            try { to.close(); } catch (IOException ignored) {}
        }
    }

    private static Thread daemon(Runnable action) {
        var thread = new Thread(action);
        thread.setDaemon(true);
        thread.start();
        return thread;
    }

    private void run() throws IOException {
        try (var listener = host ? context.getServerSocketFactory().createServerSocket() : new ServerSocket()) {
            if (listener instanceof SSLServerSocket server) {
                server.setEnabledProtocols(PROTOCOLS);
                server.setNeedClientAuth(true);
            }
            listener.bind(listen, 4);
            listener.setSoTimeout(1000);
            long until = System.nanoTime() + TimeUnit.MINUTES.toNanos(30);
            System.out.println("LISTEN " + listen + " (stop or 30 min)");
            daemon(() -> {
                try (var console = new BufferedReader(new InputStreamReader(System.in))) {
                    for (String s; (s = console.readLine()) != null;) {
                        if ("stop".equals(s.strip())) break;
                    }
                    listener.close();
                } catch (IOException ignored) {}
            });
            while (!listener.isClosed() && System.nanoTime() - until < 0) {
                try {
                    Socket incoming = listener.accept();
                    if (!incoming.getInetAddress().equals(host ? remote : listen.getAddress()) || !slots.tryAcquire()) {
                        incoming.close();
                    } else {
                        daemon(() -> serve(incoming));
                    }
                } catch (SocketTimeoutException tick) {
                    // 到期自动结束，不依赖操作员关窗。
                } catch (SocketException closing) {
                    if (!listener.isClosed()) throw closing;
                }
            }
        }
    }

    public static void main(String[] args) throws Exception {
        new PairLink(args).run();
    }
}
