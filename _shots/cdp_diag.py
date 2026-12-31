# -*- coding: utf-8 -*-
"""CDP 诊断：读页面路由/游客态，测试 hash 切换。"""
import base64, json, os, socket, struct, sys, time, urllib.request

def connect():
    with urllib.request.urlopen("http://127.0.0.1:9223/json/list") as r:
        targets = json.load(r)
    page = next(t for t in targets if t.get("type") == "page" and t.get("webSocketDebuggerUrl"))
    rest = page["webSocketDebuggerUrl"].split("ws://", 1)[1]
    host_port, path = rest.split("/", 1)
    host, port = host_port.split(":")
    s = socket.create_connection((host, int(port)), timeout=15)
    key = base64.b64encode(b"0123456789abcdef").decode()
    req = (f"GET /{path} HTTP/1.1\r\nHost: {host}:{port}\r\nUpgrade: websocket\r\n"
           f"Connection: Upgrade\r\nSec-WebSocket-Key: {key}\r\nSec-WebSocket-Version: 13\r\n\r\n")
    s.sendall(req.encode())
    buf = b""
    while b"\r\n\r\n" not in buf:
        buf += s.recv(4096)
    return s

def send_msg(s, payload):
    data = payload.encode("utf-8")
    mask = b"\x11\x22\x33\x44"
    masked = bytes(b ^ mask[i % 4] for i, b in enumerate(data))
    hdr = b"\x81"
    n = len(data)
    if n < 126:
        hdr += bytes([0x80 | n])
    elif n < 65536:
        hdr += bytes([0x80 | 126]) + struct.pack(">H", n)
    else:
        hdr += bytes([0x80 | 127]) + struct.pack(">Q", n)
    s.sendall(hdr + mask + masked)

def recv_exact(s, n):
    out = b""
    while len(out) < n:
        chunk = s.recv(min(65536, n - len(out)))
        if not chunk:
            raise EOFError
        out += chunk
    return out

def recv_msg(s):
    b1, b2 = recv_exact(s, 2)
    n = b2 & 0x7F
    if n == 126:
        n = struct.unpack(">H", recv_exact(s, 2))[0]
    elif n == 127:
        n = struct.unpack(">Q", recv_exact(s, 8))[0]
    return recv_exact(s, n).decode("utf-8", errors="replace")

def call(s, method, params=None):
    call.mid += 1
    send_msg(s, json.dumps({"id": call.mid, "method": method, "params": params or {}}))
    while True:
        msg = json.loads(recv_msg(s))
        if msg.get("id") == call.mid:
            return msg

call.mid = 0
s = connect()
call(s, "Runtime.enable")
res = call(s, "Runtime.evaluate", {"expression": "JSON.stringify({hash: location.hash, guest: (window.__shiwu_diag ? 'n/a' : 'n/a')})"})
print("hash:", res["result"]["result"].get("value"))

# 切 hash 到 /generate，观察
call(s, "Runtime.evaluate", {"expression": "location.hash = '#/generate'; 'set'"})
time.sleep(2)
res = call(s, "Runtime.evaluate", {"expression": "JSON.stringify({hash: location.hash, guestHintVisible: !!document.querySelector('.guest-hint'), page: document.querySelector('.page') ? document.querySelector('.page').className : 'none'})"})
print("after:", res["result"]["result"].get("value"))
s.close()
