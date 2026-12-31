# -*- coding: utf-8 -*-
"""复现 GUEST 流程，逐步检查 hash/DOM/JS 异常。"""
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
    data = payload.encode("utf-8")
    mask = b"\x11\x22\x33\x44"
    masked = bytes(b ^ mask[i % 4] for i, b in enumerate(data))
    hdr = b"\x81"
    n = len(data)
    if n < 126:
        hdr += bytes([0x80 | n])
    else:
        hdr += bytes([0x80 | 126]) + struct.pack(">H", n)
    s.sendall(hdr + mask + masked)

def recv_exact(s, n):
    out = b""
    while len(out) < n:
        out += s.recv(min(65536, n - len(out)))
    return out

def recv_msg(s):
    b1, b2 = recv_exact(s, 2)
    n = b2 & 0x7F
    if n == 126:
        n = struct.unpack(">H", recv_exact(s, 2))[0]
    return recv_exact(s, n).decode("utf-8", "replace")

mid = [0]
def call(s, method, params=None):
    mid[0] += 1
    send_msg(s, json.dumps({"id": mid[0], "method": method, "params": params or {}}))
    events = []
    while True:
        msg = json.loads(recv_msg(s))
        if msg.get("id") == mid[0]:
            return msg, events

s = connect()
call(s, "Runtime.enable")
# 清空并到登录页
call(s, "Runtime.evaluate", {"expression": "localStorage.clear(); location.hash = '#/'; location.reload(); 'ok'"})
time.sleep(3)
print("1 登录页:", call(s, "Runtime.evaluate", {"expression": "location.hash + ' | ' + (document.querySelector('.guest-btn') ? '有游客按钮' : '无')"})[0]["result"]["result"].get("value"))
# 点游客按钮
call(s, "Runtime.evaluate", {"expression": "document.querySelector('.guest-btn').click(); 'ok'"})
time.sleep(2.5)
print("2 游客进入:", call(s, "Runtime.evaluate", {"expression": "location.hash + ' | ' + (document.querySelector('.page')?.className || 'none')"})[0]["result"]["result"].get("value"))
# 切生成页，捕获异常事件
res, events = call(s, "Runtime.evaluate", {"expression": "location.hash = '#/generate'; 'ok'"})
time.sleep(2.5)
print("3 切生成页:", call(s, "Runtime.evaluate", {"expression": "location.hash + ' | ' + (document.querySelector('.page')?.className || 'none')"})[0]["result"]["result"].get("value"))
# 主动读 Vue Router 当前路由
print("4 router:", call(s, "Runtime.evaluate", {"expression": "(document.querySelector('#app').__vue_app__ ? JSON.stringify({path: document.querySelector('#app').__vue_app__.config.globalProperties.$route.path}) : 'no-app')"})[0]["result"]["result"].get("value"))
s.close()
