# Real-Time Crop Advisory System — Next Level

This version upgrades the working prototype with:

- Real-time ESP32 / Python sensor input
- Java HTTP backend and rule engine
- Crop selection (Rice, Groundnut, Cotton, Maize)
- Live sensor history chart
- CSV sensor history
- Field-zone status cards
- Rule-based alerts
- Python multiple-linear-regression yield prototype
- ESP32 hardware sketch

## Architecture

ESP32 / Sensor Simulator
        |
        v
Java HTTP API
        |
        +--> Rule Engine --> irrigation + fertilizer + alerts
        |
        +--> CSV history --> live chart
        |
        +--> Python regression --> yield estimate
        |
        v
Web dashboard

## Project structure

- `java/Main.java` — HTTP API, live data, history, crop selection, alerts, zones
- `java/RuleEngine.java` — advisory rules
- `java/FieldGraph.java` — zone/soil/crop graph and BFS
- `python/sensor_simulator.py` — live PC sensor simulator
- `python/yield_prediction.py` — transparent multiple-linear-regression prototype
- `python/yield_dataset.csv` — small demo training dataset
- `web/index.html` — live dashboard
- `esp32/crop_sensor.ino` — real ESP32 sensor node
- `data/sensor_log.csv` — generated history

## Run on Windows

Open PowerShell in the folder containing `java`, `python`, `web`, and `data`.

Compile:

```powershell
javac -d java (Get-ChildItem .\java\*.java).FullName
```

Start Java:

```powershell
java -cp java Main
```

Keep this terminal running.

Open:

```text
http://localhost:8080
```

Open a second PowerShell window in the same project folder and run:

```powershell
python .\python\sensor_simulator.py
```

The dashboard should update every 2 seconds.

## Important Windows note

PowerShell does not expand `java\*.java` for `javac` the same way a Unix shell does. Use the `Get-ChildItem` compile command above.

## Yield model note

The included regression model is a **demo/academic prototype** trained from the bundled small dataset. It demonstrates the ML pipeline and should not be treated as an agronomic production model. For a real deployment, replace the demo dataset with validated local crop/soil/weather records and evaluate the model properly.

## Real ESP32 mode

1. Open `esp32/crop_sensor.ino` in Arduino IDE.
2. Install ESP32 board support and the DHT library.
3. Set Wi-Fi credentials.
4. Set `SERVER_URL` to the PC's LAN IP, for example:
   `http://192.168.1.10:8080/api/sensor`
5. Keep the Java server running on the PC.
6. Connect ESP32 and PC to the same Wi-Fi network.
7. Upload the sketch.

The simulator and ESP32 are alternative data sources; use only one at a time for a clean demo.

## Demo flow

1. Start Java.
2. Start the sensor simulator.
3. Open the dashboard.
4. Change the crop from the dropdown.
5. Watch sensor values and the live history update.
6. Show irrigation/fertilizer advice and the alert.
7. Show Zone A/B/C status.
8. Explain how the same API can receive real ESP32 sensor data.
