import json
import sys
import time
import urllib.request
import urllib.error
from datetime import datetime, timedelta

if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8")

BASE = "http://127.0.0.1:8080"


def call(method, path, body=None, token=None, headers=None):
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    if headers:
        for k, v in headers.items():
            req.add_header(k, v)
    try:
        with urllib.request.urlopen(req, timeout=10) as resp:
            return resp.status, json.loads(resp.read().decode())
    except urllib.error.HTTPError as e:
        return e.code, json.loads(e.read().decode())


ts = str(int(time.time()))[-6:]
username = "notify_" + ts
password = "Notify12345"

status, body = call("POST", "/api/auth/register", {"username": username, "password": password, "nickname": "通知测试"})
print("register:", status, body)
assert body["code"] == 0, body

status, body = call("POST", "/api/auth/login", {"username": username, "password": password})
print("login:", status, body["code"], body["data"].get("user"))
assert body["code"] == 0, body
token = body["data"]["token"]
user_id = body["data"]["user"]["id"]

status, body = call("GET", "/api/screenings")
assert body["code"] == 0, body
screenings = [
    s for s in body["data"]
    if datetime.fromisoformat(s["startTime"]) > datetime.now() + timedelta(minutes=6)
]
assert screenings, "没有 6 分钟后开场的场次，请先在管理端新建场次"

seat = None
screening_id = None
for screening in screenings:
    status, body = call("GET", f"/api/seat-maps/{screening['id']}", token=token)
    assert body["code"] == 0, body
    seats = [s for s in body["data"]["seats"] if s["status"] == "AVAILABLE"]
    if seats:
        screening_id = screening["id"]
        seat = seats[0]
        print("screening:", screening_id, screening["movieTitle"], screening["startTime"],
              "available=", len(seats))
        break
assert seat is not None, "未来场次均无可用座位"
print("seat:", seat["seatId"], seat["rowNo"], seat["colNo"], seat["price"])

status, body = call("POST", "/api/orders", {"screeningId": screening_id, "seatIds": [seat["seatId"]]}, token=token)
print("create:", status, body["code"], body["data"]["orderNo"], body["data"]["status"])
assert body["code"] == 0, body
order_no = body["data"]["orderNo"]

status, body = call("POST", f"/api/payments/{order_no}/prepay", token=token)
print("prepay:", status, body["code"], body["data"]["outTradeNo"])
assert body["code"] == 0, body
pay = body["data"]

callback = {"outTradeNo": pay["outTradeNo"], "amount": pay["amount"],
            "timestamp": pay["timestamp"], "sign": pay["sign"]}
status, body = call("POST", "/api/payments/mock/callback", callback)
print("callback:", status, body["code"])
assert body["code"] == 0, body

time.sleep(5)

status, body = call("GET", "/api/notifications/my?page=1&size=10", token=token)
print("notifications:", status, json.dumps(body, ensure_ascii=False)[:600])
assert body["code"] == 0 and body["data"]["total"] >= 1, body
item = body["data"]["records"][0]
assert item["type"] == "ORDER_PAID" and not item["read"], item

status, body = call("GET", "/api/notifications/unread-count", token=token)
print("unread before:", body)
assert body["data"] >= 1

status, body = call("POST", f"/api/notifications/{item['id']}/read", token=token)
print("mark read:", status, body)
assert body["code"] == 0

status, body = call("GET", "/api/notifications/unread-count", token=token)
print("unread after:", body)
assert body["data"] == 0

status, body = call("GET", "/api/notifications/my", headers={"X-User-Id": str(user_id)})
print("no-token via gateway:", status, body["code"])

print("E2E OK order=%s user=%s" % (order_no, username))
