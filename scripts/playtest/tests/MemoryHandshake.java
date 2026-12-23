import javax.net.ssl.*;
import java.io.*;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.concurrent.*;

/** 让 JSSE 通过两条内存管道做实际握手，和操作系统监听测试分开。 */
public final class MemoryHandshake {
    static final class Pipe extends Socket {
        final PipedInputStream input = new PipedInputStream(1024 * 256);
        final PipedOutputStream output = new PipedOutputStream();

        public boolean isConnected() { return true; }
        public InetAddress getInetAddress() { return InetAddress.getLoopbackAddress(); }
        public int getPort() { return PairLink.LINK; }
        public InputStream getInputStream() { return input; }
        public OutputStream getOutputStream() { return output; }
        public void setSoTimeout(int timeout) {}
        public void setTcpNoDelay(boolean enabled) {}
        public void shutdownOutput() throws IOException { output.close(); }
        public int getSoTimeout() { return 0; }
        public void close() throws IOException {
            input.close();
            output.close();
            super.close();
        }
    }

    static SSLSocket session(PairLink link, Pipe pipe, boolean host) throws IOException {
        var socket = (SSLSocket) link.context.getSocketFactory()
                .createSocket(pipe, "localhost", PairLink.LINK, true);
        socket.setUseClientMode(!host);
        if (host) socket.setNeedClientAuth(true);
        return socket;
    }

    static void connect(Pipe a, Pipe b) throws IOException {
        a.input.connect(b.output);
        b.input.connect(a.output);
    }

    // 将两端实际的桥接逻辑放在一条 TLS 会话两侧。收发任意二进制数据，模拟服务端先结束。
    static void forward(PairLink host, PairLink guest) throws Exception {
        var workers = Executors.newFixedThreadPool(2);
        try (var a = new Pipe(); var b = new Pipe(); var game = new Pipe();
             var serverPort = new Pipe(); var player = new Pipe(); var clientPort = new Pipe()) {
            connect(a, b);
            connect(game, serverPort);
            connect(player, clientPort);
            var left = workers.submit(() -> {
                try (var server = session(host, a, true)) {
                    host.authenticate(server);
                    PairLink.bridge(serverPort, server);
                }
                return null;
            });
            var right = workers.submit(() -> {
                try (var client = session(guest, b, false)) {
                    guest.authenticate(client);
                    PairLink.bridge(clientPort, client);
                }
                return null;
            });
            byte[] payload = new byte[92000];
            new java.util.Random(72620261223L).nextBytes(payload);
            player.output.write(payload);
            if (!Arrays.equals(game.input.readNBytes(payload.length), payload)) throw new AssertionError();
            game.output.write(payload);
            if (!Arrays.equals(player.input.readNBytes(payload.length), payload)) throw new AssertionError();
            game.shutdownOutput();
            if (player.input.read() != -1) throw new AssertionError();
            player.shutdownOutput();
            left.get(5, TimeUnit.SECONDS);
            right.get(5, TimeUnit.SECONDS);
        } finally {
            workers.shutdownNow();
        }
    }

    static void trial(PairLink host, PairLink guest, boolean expected) throws Exception {
        var executor = Executors.newSingleThreadExecutor();
        try (var a = new Pipe(); var b = new Pipe()) {
            connect(a, b);
            byte[] sample = new byte[64000];
            for (int i = 0; i < sample.length; i++) sample[i] = (byte) i;
            var result = executor.submit(() -> {
                try (var server = session(host, a, true)) {
                    host.authenticate(server);
                    if (!"TLSv1.3".equals(server.getSession().getProtocol())) throw new AssertionError();
                    server.getOutputStream().write(1);
                    byte[] bytes = server.getInputStream().readNBytes(sample.length);
                    if (!Arrays.equals(bytes, sample)) throw new AssertionError("Invalid request");
                    server.getOutputStream().write(bytes);
                    return true;
                } catch (SSLHandshakeException | SSLPeerUnverifiedException rejected) {
                    return false;
                }
            });
            boolean accepted = false;
            try (var client = session(guest, b, false)) {
                guest.authenticate(client);
                if (client.getInputStream().read() == 1) {
                    client.getOutputStream().write(sample);
                    accepted = Arrays.equals(sample, client.getInputStream().readNBytes(sample.length));
                }
            } catch (IOException failure) {
                if (expected) throw failure;
            }
            if (result.get(5, TimeUnit.SECONDS) != expected || accepted != expected) {
                throw new AssertionError("Unexpected authentication outcome");
            }
        } finally {
            executor.shutdownNow();
        }
    }

    public static void main(String[] args) throws Exception {
        var root = Path.of(args[0]);
        String a = root.resolve("TableA").toString(), b = root.resolve("TableB").toString();
        var host = new PairLink("test-host", a, b + "/public.cer");
        var guest = new PairLink("test-guest", b, a + "/public.cer");
        trial(host, guest, true);
        trial(host, guest, true);
        forward(host, guest);
        trial(host, new PairLink("test-guest", root.resolve("OtherB").toString(), a + "/public.cer"), false);
        trial(new PairLink("test-host", root.resolve("OtherA").toString(), b + "/public.cer"), guest, false);
        System.out.println("PASS in-memory TLS 1.3, reconnect, bidirectional bytes and unpaired host/guest rejection");
    }
}
