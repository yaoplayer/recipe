# -*- coding: utf-8 -*-
"""宽屏验证：模拟 1720x900 视口，游客态进菜谱库，点击猫触发泡泡，截图。"""
import base64, json, socket, struct, time, urllib.request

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
    data = payload.encode("utf-8"); mask = b"\x11\x22\x33\x44"
    masked = bytes(b ^ mask[i % 4] for i, b in enumerate(data))
    hdr = b"\x81"; n = len(data)
    hdr += bytes([0x80 | n]) if n < 126 else bytes([0x80 | 126]) + struct.pack(">H", n)
    s.sendall(hdr + mask + masked)

def recv_exact(s, n):
    out = b""
    while len(out) < n:
        out += s.recv(min(65536, n - len(out)))
    return out

def recv_msg(s):
    b1, b2 = recv_exact(s, 2); n = b2 & 0x7F
    if n == 126:
        n = struct.unpack(">H", recv_exact(s, 2))[0]
    return recv_exact(s, n).decode("utf-8", "replace")

mid = [0]
def call(s, method, params=None):
    mid[0] += 1
    send_msg(s, json.dumps({"id": mid[0], "method": method, "params": params or {}}))
    while True:
        msg = json.loads(recv_msg(s))
        if msg.get("id") == mid[0]:
            return msg

s = connect()
# 模拟宽屏
call(s, "Emulation.setDeviceMetricsOverride",
     {"width": 1720, "height": 900, "deviceScaleFactor": 1, "mobile": False})
call(s, "Runtime.enable")
call(s, "Runtime.evaluate", {"expression": "localStorage.clear(); location.hash = '#/'; location.reload(); 'ok'"})
time.sleep(4)
call(s, "Runtime.evaluate", {"expression": "document.querySelector('.guest-btn') && document.querySelector('.guest-btn').click(); 'ok'"})
time.sleep(3)
state = call(s, "Runtime.evaluate", {"expression": "JSON.stringify({hash: location.hash, season: !!document.querySelector('.side-season') && getComputedStyle(document.querySelector('.side-season')).display, page: document.querySelector('.page')?.className})"})
print("状态:", state["result"]["result"].get("value"))
# 点猫触发泡泡
call(s, "Runtime.evaluate", {"expression": "document.querySelector('.cat-site') && document.querySelector('.cat-site').click(); 'ok'"})
time.sleep(1)
res = call(s, "Page.captureScreenshot", {"format": "png"})
png = base64.b64decode(res["result"]["data"])
open(r"D:\java_program\recipe\_shots\v_wide_cat.png", "wb").write(png)
print("saved v_wide_cat.png", len(png))
# 等泡泡消失后再截一张（泡泡保持3秒验证）
time.sleep(4)
res = call(s, "Page.captureScreenshot", {"format": "png"})
png = base64.b64decode(res["result"]["data"])
open(r"D:\java_program\recipe\_shots\v_wide_cat_gone.png", "wb").write(png)
print("saved v_wide_cat_gone.png", len(png))
call(s, "Emulation.clearDeviceMetricsOverride")
s.close()
