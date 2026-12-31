# -*- coding: utf-8 -*-
"""轻量 CDP 截图：注入 token 到 localStorage 后截图指定 hash 路由页面。
用法: python cdp_shot.py <hash_route> <out_png> [height]
依赖: 127.0.0.1:9223 上已运行 --remote-debugging-port=9223 的 Chrome
"""
import base64, json, os, socket, struct, sys, urllib.request

ROUTE = sys.argv[1] if len(sys.argv) > 1 else "/recipes"
OUT = sys.argv[2] if len(sys.argv) > 2 else "shot.png"
HEIGHT = int(sys.argv[3]) if len(sys.argv) > 3 else 900

# 1. 找到页面 target
with urllib.request.urlopen("http://127.0.0.1:9223/json/list") as r:
    targets = json.load(r)
page = next(t for t in targets if t.get("type") == "page" and t.get("webSocketDebuggerUrl"))
ws_url = page["webSocketDebuggerUrl"]  # ws://localhost:9223/devtools/page/XXX
rest = ws_url.split("ws://", 1)[1]
host_port, path = rest.split("/", 1)
host, port = host_port.split(":")
port = int(port)

# 2. 手工 WebSocket 握手
key = base64.b64encode(b"0123456789abcdef").decode()
s = socket.create_connection((host, port), timeout=15)
req = (f"GET /{path} HTTP/1.1\r\nHost: {host}:{port}\r\nUpgrade: websocket\r\n"
       f"Connection: Upgrade\r\nSec-WebSocket-Key: {key}\r\nSec-WebSocket-Version: 13\r\n\r\n")
s.sendall(req.encode())
buf = b""
while b"\r\n\r\n" not in buf:
    buf += s.recv(4096)
assert b"101" in buf.split(b"\r\n")[0], buf[:200]

def send_msg(payload: str):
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

def recv_exact(n):
    out = b""
    while len(out) < n:
        chunk = s.recv(min(65536, n - len(out)))
        if not chunk:
            raise EOFError
        out += chunk
    return out

def recv_msg():
    b1, b2 = recv_exact(2)
    n = b2 & 0x7F
    if n == 126:
        n = struct.unpack(">H", recv_exact(2))[0]
    elif n == 127:
        n = struct.unpack(">Q", recv_exact(8))[0]
    return recv_exact(n).decode("utf-8", errors="replace")

mid = [0]
def call(method, params=None):
    mid[0] += 1
    send_msg(json.dumps({"id": mid[0], "method": method, "params": params or {}}))
    # 读到对应 id 的响应
    while True:
        msg = json.loads(recv_msg())
        if msg.get("id") == mid[0]:
            return msg

# 3. 注入 token 后导航
call("Runtime.enable")
if os.environ.get("CLEAN") == "1":
    call("Runtime.evaluate", {"expression": "localStorage.clear(); 'cleared'"})
    TOKEN = ""
else:
    TOKEN = open(r"D:\java_program\recipe\_shots\demo_token.txt", encoding="utf-8").read().strip()
if TOKEN:
    expr = ("localStorage.setItem('shiwu_ai_token', %s);" % json.dumps(TOKEN))
    call("Runtime.evaluate", {"expression": expr})
call("Page.navigate", {"url": "http://localhost:8081/#" + ROUTE})

import time
time.sleep(2)
call("Page.reload", {"ignoreCache": True})
time.sleep(2)
if os.environ.get("GUEST") == "1":
    # 在登录页点"先不登录，随便逛逛菜谱库"进入游客模式
    call("Runtime.evaluate", {"expression": "document.querySelector('.guest-btn') && document.querySelector('.guest-btn').click(); 'ok'"})
    time.sleep(2.5)
    if ROUTE != "/recipes":
        call("Runtime.evaluate", {"expression": "location.hash = '#" + ROUTE + "'; 'ok'"})
        time.sleep(3)
if os.environ.get("CLICK_CAT") == "1":
    call("Runtime.evaluate", {"expression": "document.querySelector('.cat-site') && document.querySelector('.cat-site').click(); 'ok'"})
    time.sleep(1)
time.sleep(1)

# 4. 截图
res = call("Page.captureScreenshot", {"format": "png"})
png = base64.b64decode(res["result"]["data"])
with open(OUT, "wb") as f:
    f.write(png)
print("saved:", OUT, len(png), "bytes")
s.close()
