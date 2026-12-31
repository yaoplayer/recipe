# -*- coding: utf-8 -*-
"""纯截图：不对页面做任何导航/刷新，直接截当前 target 画面。"""
import base64, json, socket, struct, sys, urllib.request

OUT = sys.argv[1] if len(sys.argv) > 1 else "pure_shot.png"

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

def send_msg(payload):
    data = payload.encode("utf-8"); mask = b"\x11\x22\x33\x44"
    masked = bytes(b ^ mask[i % 4] for i, b in enumerate(data))
    hdr = b"\x81"; n = len(data)
    hdr += bytes([0x80 | n]) if n < 126 else bytes([0x80 | 126]) + struct.pack(">H", n)
    s.sendall(hdr + mask + masked)

def recv_exact(n):
    out = b""
    while len(out) < n:
        out += s.recv(min(65536, n - len(out)))
    return out

def recv_msg():
    b1, b2 = recv_exact(2); n = b2 & 0x7F
    if n == 126:
        n = struct.unpack(">H", recv_exact(2))[0]
    return recv_exact(n).decode("utf-8", "replace")

mid = [0]
def call(method, params=None):
    mid[0] += 1
    send_msg(json.dumps({"id": mid[0], "method": method, "params": params or {}}))
    while True:
        msg = json.loads(recv_msg())
        if msg.get("id") == mid[0]:
            return msg

res = call("Page.captureScreenshot", {"format": "png"})
png = base64.b64decode(res["result"]["data"])
with open(OUT, "wb") as f:
    f.write(png)
print("saved:", OUT, len(png), "bytes")
s.close()
