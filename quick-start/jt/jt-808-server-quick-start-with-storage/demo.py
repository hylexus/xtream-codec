"""在本机模拟 JT/T 808 终端。默认发送心跳，可选上传一份图片或视频。"""

import argparse
import base64
import functools
import json
import operator
import socket
import struct
import time
import urllib.request
from pathlib import Path

API = "http://127.0.0.1:8888/api/jt-808-quick-start-with-storage/v1/data-query"
TERMINAL = bytes.fromhex("00000000013912344329")
HEARTBEAT = bytes.fromhex("7e0002400001000000000139123443290000377e")
PNG = base64.b64decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=")


def frame(message, body, sequence):
    payload = struct.pack(">HHB10sH", message, 0x4000 | len(body), 1, TERMINAL, sequence) + body
    payload += bytes([functools.reduce(operator.xor, payload)])
    return b"\x7e" + payload.replace(b"\x7d", b"\x7d\x01").replace(b"\x7e", b"\x7d\x02") + b"\x7e"


def receive(sock):
    if sock.recv(1) != b"\x7e":
        raise ValueError("未收到 JT/T 808 帧头")
    data = bytearray()
    while True:
        byte = sock.recv(1)
        if not byte:
            raise EOFError("应答中断")
        if byte == b"\x7e":
            break
        data.extend(byte)
    data = data.replace(b"\x7d\x02", b"\x7e").replace(b"\x7d\x01", b"\x7d")
    assert functools.reduce(operator.xor, data) == 0, "校验码错误"
    return int.from_bytes(data[:2], "big"), data[17:-1]


def rows(path):
    with urllib.request.urlopen(API + "/" + path + "?pageSize=100", timeout=5) as response:
        return json.load(response)["data"]


def alarm(sock, kind=0x64):
    stamp = bytes.fromhex(time.strftime("%y%m%d%H%M%S"))
    alarm_id = b"1234567" + stamp + bytes([1, 1, 0])
    extra = bytes({0x64: 23, 0x65: 23, 0x66: 16, 0x67: 17}[kind]) + stamp + bytes(2) + alarm_id
    if kind == 0x66:
        extra += bytes(1)
    body = bytes(22) + stamp + bytes([kind, len(extra)]) + extra
    sock.sendall(frame(0x0200, body, kind))
    replies = dict([receive(sock), receive(sock)])
    assert replies[0x8001][-1] == 0
    command = replies[0x9208]
    pos = 1 + command[0]
    ip = command[1:pos].decode()
    tcp, udp = struct.unpack_from(">HH", command, pos)
    assert command[pos + 4:pos + 20] == alarm_id
    print(f"0x9208 附件地址 {ip}，TCP {tcp}，UDP {udp}")
    return alarm_id, command[pos + 20:pos + 52], tcp


def upload(alarm_id, number, tcp, path):
    data = path.read_bytes() if path else PNG
    suffix = path.suffix.lower() if path else ".png"
    kind = 2 if suffix == ".mp4" else 0
    name = ("demo-" + str(time.time_ns()) + suffix).encode()
    filename = bytes([len(name)]) + name
    size = struct.pack(">I", len(data))
    group = b"1234567" + alarm_id + number + bytes([0, 1]) + filename + size
    info = filename + bytes([kind]) + size
    with socket.create_connection(("127.0.0.1", tcp), 10) as sock:
        for sequence, (message, body) in enumerate([(0x1210, group), (0x1211, info)], 1):
            sock.sendall(frame(message, body, sequence))
            code, reply = receive(sock)
            assert code == 0x8001 and reply[-1] == 0, hex(message)
        step = min(16384, max(1, len(data) // 2))
        for offset in range(0, len(data), step):
            chunk = data[offset:offset + step]
            sock.sendall(struct.pack(">4s50sII", b"01cd", name, offset, len(chunk)) + chunk)
        sock.sendall(frame(0x1212, info, 3))
        code, reply = receive(sock)
        assert code == 0x9212 and reply[-2:] == bytes(2), "上传未完成"
    row = next(item for item in rows("attachment-info") if item["fileName"] == name.decode())
    url = "http://127.0.0.1:8888" + row["previewUrl"]
    with urllib.request.urlopen(url, timeout=10) as response:
        assert response.read() == data
    request = urllib.request.Request(url, headers={"Range": "bytes=1-3"})
    with urllib.request.urlopen(request, timeout=5) as response:
        assert response.status == 206 and response.read() == data[1:4]
        assert response.headers["Content-Range"] == f"bytes 1-3/{len(data)}"
    print("0x9212 上传完成，已校验原文件与范围读取", url)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--attachment", nargs="?", const=True, type=Path, help="上传内置 PNG 或指定的本地图片、MP4")
    args = parser.parse_args()
    with socket.create_connection(("127.0.0.1", 3927), 5) as client:
        client.sendall(HEARTBEAT)
        code, ack = receive(client)
        assert code == 0x8001 and ack == bytes.fromhex("0000000200")
        print("0x0002 心跳已收到 0x8001 应答")
        if args.attachment:
            upload(*alarm(client), None if args.attachment is True else args.attachment)
