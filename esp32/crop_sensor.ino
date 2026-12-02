/*
  REAL-TIME CROP ADVISORY - ESP32 SENSOR NODE

  Example sensors:
  - Capacitive soil moisture sensor -> GPIO 34
  - DHT22 -> GPIO 4
  - Rain sensor digital output -> GPIO 27

  Install "DHT sensor library" in Arduino IDE.

  IMPORTANT:
  Set your Wi-Fi and the PC's LAN IP below.
  Example: http://192.168.1.10:8080/api/sensor
*/

#include <WiFi.h>
#include <HTTPClient.h>
#include "DHT.h"

#define SOIL_PIN 34
#define DHT_PIN 4
#define RAIN_PIN 27
#define DHT_TYPE DHT22

const char* WIFI_SSID = "YOUR_WIFI_NAME";
const char* WIFI_PASSWORD = "YOUR_WIFI_PASSWORD";
const char* SERVER_URL = "http://YOUR_PC_IP:8080/api/sensor";

DHT dht(DHT_PIN, DHT_TYPE);

void setup() {
  Serial.begin(115200);
  pinMode(RAIN_PIN, INPUT);
  dht.begin();

  WiFi.begin(WIFI_SSID, WIFI_PASSWORD);
  Serial.print("Connecting WiFi");

  while (WiFi.status() != WL_CONNECTED) {
    delay(500);
    Serial.print(".");
  }

  Serial.println();
  Serial.print("ESP32 IP: ");
  Serial.println(WiFi.localIP());
}

void loop() {
  if (WiFi.status() != WL_CONNECTED) {
    WiFi.reconnect();
    delay(1000);
    return;
  }

  int raw = analogRead(SOIL_PIN);

  // Example calibration only. Adjust for your actual sensor.
  float moisture = map(raw, 3200, 1200, 0, 100);
  moisture = constrain(moisture, 0, 100);

  float temperature = dht.readTemperature();
  float humidity = dht.readHumidity();

  // Simple prototype rainfall indication:
  // rain sensor wet -> approximate small rainfall event.
  int rainState = digitalRead(RAIN_PIN);
  float rainfall = (rainState == LOW) ? 5.0 : 0.0;

  if (isnan(temperature)) temperature = 0;
  if (isnan(humidity)) humidity = 0;

  String json = "{";
  json += "\"soilMoisture\":" + String(moisture, 2) + ",";
  json += "\"temperature\":" + String(temperature, 2) + ",";
  json += "\"humidity\":" + String(humidity, 2) + ",";
  json += "\"rainfall\":" + String(rainfall, 2);
  json += "}";

  HTTPClient http;
  http.begin(SERVER_URL);
  http.addHeader("Content-Type", "application/json");

  int code = http.POST(json);

  Serial.print("Sent: ");
  Serial.println(json);
  Serial.print("HTTP: ");
  Serial.println(code);

  http.end();
  delay(5000);
}
