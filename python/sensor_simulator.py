import json, random, time
from urllib.request import Request, urlopen

URL = "http://localhost:8080/api/sensor"

while True:
    data = {
        "soilMoisture": round(random.uniform(25, 75), 2),
        "temperature": round(random.uniform(24, 36), 2),
        "humidity": round(random.uniform(45, 85), 2),
        "rainfall": round(random.uniform(0, 25), 2)
    }

    req = Request(
        URL,
        data=json.dumps(data).encode(),
        headers={"Content-Type": "application/json"},
        method="POST"
    )
    try:
        urlopen(req, timeout=3).read()
        print("LIVE SENSOR:", data)
    except Exception as e:
        print("Server unavailable:", e)

    time.sleep(3)
