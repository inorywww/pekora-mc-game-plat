"""在 127.0.0.1 独立运行，不访问游戏目录、已有证书和局域网。"""
import contextlib
import hashlib
from pathlib import Path
import queue
import socket
import subprocess
import tempfile
import threading
import unittest

SRC = Path(__file__).resolve().parents[1]
LOOP = '127.0.0.1'
GAME, LINK, GUEST = 25567, 25568, 25569


class PairTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        tmp = tempfile.TemporaryDirectory()
        cls.addClassCleanup(tmp.cleanup)
        cls.work = Path(tmp.name).resolve()
        subprocess.run(['javac', '--release', '17', '-encoding', 'UTF-8', '-d', cls.work, SRC / 'PairIdentity.java',
                        SRC / 'PairLink.java', SRC / 'tests/MemoryHandshake.java'], check=True)
        cls.java = ['java', '-Dfile.encoding=UTF-8', '-cp', cls.work]
        for role in ('TableA', 'TableB', 'OtherB', 'OtherA'):
            name = 'Table' + role[-1]
            result = subprocess.run(cls.java + ['PairIdentity', name, cls.work / role],
                                    check=True, capture_output=True, encoding='utf-8', timeout=20)
            data = (cls.work / role / 'public.cer').read_bytes()
            if hashlib.sha256(data).hexdigest() not in result.stdout:
                raise AssertionError('Public fingerprint mismatch')

    def cli(self, role, local, peer, *ips):
        return self.java + ['PairLink', role, self.work / local, self.work / peer / 'public.cer', *ips]

    def test_in_memory_authentication(self):
        subprocess.run(self.java + ['MemoryHandshake', self.work], check=True, timeout=24)

    def test_reject_arguments(self):
        for args in [('test-host', 'TableB', 'TableA'), ('test-guest', 'TableB', 'OtherB'),
                     ('host', 'TableA', 'TableB'), ('test-host', 'TableA', 'TableB', '10.0.0.1')]:
            self.rejected(self.cli(*args))
        for ip in ('0.0.0.0', '8.8.8.8', '::1', 'example.org', '127.0.0.1', '10.0.0.01'):
            self.rejected(self.cli('guest', 'TableB', 'TableA', '192.168.7.8', ip))
        self.rejected(self.java + ['PairIdentity', 'TableA', self.work / 'TableA'])

    def rejected(self, cmd):
        result = subprocess.run(cmd, capture_output=True, stdin=subprocess.DEVNULL, timeout=6)
        self.assertNotEqual(result.returncode, 0)
        self.assertNotIn(b'LISTEN ', result.stdout)

    @contextlib.contextmanager
    def link(self, host=True, guest='TableB', peer=None):
        args = (('test-host', 'TableA', peer or 'TableB') if host
                else ('test-guest', guest, peer or 'TableA'))
        with subprocess.Popen(self.cli(*args), stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                              stderr=subprocess.STDOUT, encoding='utf-8') as proc:
            lines = queue.Queue()
            def ready():
                for line in proc.stdout:
                    if line.startswith('LISTEN '):
                        lines.put(line)
                        return
                lines.put('process exited before listening')
            threading.Thread(target=ready, daemon=True).start()
            try:
                self.assertTrue(lines.get(timeout=8).startswith(f'LISTEN /{LOOP}:{LINK if host else GUEST} '))
                yield
            finally:
                if proc.poll() is None:
                    try:
                        proc.communicate('stop\n', timeout=5)
                    except subprocess.TimeoutExpired:
                        proc.kill()
                        raise
                self.assertEqual(proc.wait(), 0)

    @contextlib.contextmanager
    def server(self):
        with socket.socket() as sock:
            sock.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
            sock.bind((LOOP, GAME))
            sock.listen(2)
            sock.settimeout(6)
            yield sock

    @staticmethod
    def read(sock, n):
        buf = bytearray()
        while len(buf) < n:
            data = sock.recv(n - len(buf))
            if not data:
                break
            buf.extend(data)
        return bytes(buf)

    def test_local_reconnect_and_stop(self):
        with self.server() as mock, self.link(), self.link(False):
            for data in (b'ping', bytes(range(256)) * 300, b'reconnect'):
                with socket.create_connection((LOOP, GUEST), timeout=6) as player:
                    player.sendall(data)
                    with mock.accept()[0] as game:
                        game.settimeout(6)
                        self.assertEqual(self.read(game, len(data)), data)
                        game.sendall(data[::-1])
                        self.assertEqual(self.read(player, len(data)), data[::-1])
        for port in (GAME, GUEST, LINK):
            with socket.socket() as check:
                self.assertNotEqual(check.connect_ex((LOOP, port)), 0)

    def test_reject_unpaired(self):
        with self.server() as mock, self.link(), self.link(False, 'OtherB'):
            mock.settimeout(.35)
            for port in (LINK, GUEST):
                with socket.create_connection((LOOP, port), timeout=6) as player:
                    try:
                        player.sendall(b'no game data allowed')
                        self.assertNotIn(b'no game', player.recv(128))
                    except ConnectionResetError:
                        pass
                    with self.assertRaises(socket.timeout):
                        mock.accept()

    def test_guest_rejects_unexpected_host(self):
        # 客机只信任另一张合法的同名房主证书。
        with self.server() as mock, self.link():
            with self.link(False, 'TableB', 'OtherA'):
                with socket.create_connection((LOOP, GUEST), timeout=6) as player:
                    try:
                        self.assertEqual(player.recv(1), b'')
                    except ConnectionResetError:
                        pass
                mock.settimeout(.35)
                with self.assertRaises(socket.timeout):
                    mock.accept()


if __name__ == '__main__':
    unittest.main()
