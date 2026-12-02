import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.*;

public class Main {
    static volatile SensorData latest = new SensorData(0,0,0,0,"UNKNOWN");
    static volatile String selectedCrop = "Rice";
    static final String DATA_DIR = "data";

    public static void main(String[] args) throws Exception {
        Files.createDirectories(Paths.get(DATA_DIR));

        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);
        server.createContext("/", Main::handleRoot);
        server.createContext("/api/sensor", Main::handleSensor);
        server.createContext("/api/status", Main::handleStatus);
        server.createContext("/api/advice", Main::handleAdvice);
        server.createContext("/api/history", Main::handleHistory);
        server.createContext("/api/crop", Main::handleCrop);
        server.createContext("/api/zones", Main::handleZones);
        server.setExecutor(null);
        server.start();

        System.out.println("==========================================");
        System.out.println(" REAL-TIME CROP ADVISORY SYSTEM");
        System.out.println(" Server: http://localhost:8080");
        System.out.println(" Live dashboard + history + zones + alerts");
        System.out.println("==========================================");

        Thread.currentThread().join();
    }

    static void handleRoot(HttpExchange ex) throws IOException {
        Path p = Paths.get("web/index.html");
        if (!Files.exists(p)) {
            send(ex, 404, "text/plain", "Dashboard not found.");
            return;
        }
        send(ex, 200, "text/html", Files.readString(p));
    }

    static void handleSensor(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            send(ex, 405, "text/plain", "POST required");
            return;
        }

        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        Map<String, Double> values = parseJsonNumbers(body);

        double moisture = clamp(values.getOrDefault("soilMoisture", 0.0), 0, 100);
        double temp = values.getOrDefault("temperature", 0.0);
        double humidity = clamp(values.getOrDefault("humidity", 0.0), 0, 100);
        double rainfall = Math.max(0, values.getOrDefault("rainfall", 0.0));

        latest = new SensorData(moisture, temp, humidity, rainfall, LocalDateTime.now().toString());

        appendLog(latest);

        String input = "rainfall=" + rainfall + "\n"
                + "soil_moisture=" + moisture + "\n"
                + "temperature=" + temp + "\n"
                + "humidity=" + humidity + "\n"
                + "crop=" + selectedCrop + "\n";

        Files.writeString(Paths.get(DATA_DIR, "input.txt"), input);

        try {
            Process p = new ProcessBuilder(
                    "python", "python/yield_prediction.py"
            ).redirectErrorStream(true).start();

            String output = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            p.waitFor();
            if (!output.isBlank()) System.out.println(output.trim());
        } catch (Exception e) {
            System.out.println("Python prediction unavailable: " + e.getMessage());
        }

        send(ex, 200, "application/json", "{\"status\":\"received\"}");
    }

    static void handleStatus(HttpExchange ex) throws IOException {
        String json = String.format(Locale.US,
                "{\"soilMoisture\":%.2f,\"temperature\":%.2f,\"humidity\":%.2f,\"rainfall\":%.2f,\"timestamp\":\"%s\",\"crop\":\"%s\"}",
                latest.soilMoisture, latest.temperature, latest.humidity,
                latest.rainfall, escape(latest.timestamp), escape(selectedCrop));
        send(ex, 200, "application/json", json);
    }

    static void handleAdvice(HttpExchange ex) throws IOException {
        String soil = latest.soilMoisture < 35 ? "dry" : "wet";
        String irrigation = RuleEngine.getIrrigationAdvice(soil, latest.rainfall);
        String fertilizer = RuleEngine.getFertilizerAdvice(soil, selectedCrop);

        String prediction = "Not available";
        Path result = Paths.get(DATA_DIR, "yield_result.txt");
        if (Files.exists(result)) prediction = Files.readString(result).trim();

        String alert = buildAlert(soil, latest.rainfall, latest.temperature, latest.humidity);

        String json = String.format(Locale.US,
                "{\"irrigation\":\"%s\",\"fertilizer\":\"%s\",\"yield\":\"%s\",\"alert\":\"%s\",\"soil\":\"%s\",\"crop\":\"%s\"}",
                escape(irrigation), escape(fertilizer), escape(prediction),
                escape(alert), escape(soil), escape(selectedCrop));
        send(ex, 200, "application/json", json);
    }

    static void handleHistory(HttpExchange ex) throws IOException {
        Path p = Paths.get(DATA_DIR, "sensor_log.csv");
        List<String> rows = Files.exists(p) ? Files.readAllLines(p) : List.of();
        List<String> data = new ArrayList<>();
        for (int i = Math.max(1, rows.size() - 30); i < rows.size(); i++) {
            if (!rows.get(i).isBlank()) data.add(rows.get(i));
        }

        StringBuilder json = new StringBuilder("[");
        boolean first = true;
        for (String row : data) {
            String[] v = row.split(",");
            if (v.length < 5) continue;
            if (!first) json.append(",");
            first = false;
            json.append(String.format(Locale.US,
                    "{\"timestamp\":\"%s\",\"moisture\":%s,\"temperature\":%s,\"humidity\":%s,\"rainfall\":%s}",
                    escape(v[0]), v[1], v[2], v[3], v[4]));
        }
        json.append("]");
        send(ex, 200, "application/json", json.toString());
    }

    static void handleCrop(HttpExchange ex) throws IOException {
        if ("GET".equalsIgnoreCase(ex.getRequestMethod())) {
            send(ex, 200, "application/json",
                    "{\"crop\":\"" + escape(selectedCrop) + "\",\"options\":[\"Rice\",\"Groundnut\",\"Cotton\",\"Maize\"]}");
            return;
        }

        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            send(ex, 405, "text/plain", "GET or POST required");
            return;
        }

        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String crop = parseJsonString(body, "crop");
        if (crop == null || crop.isBlank()) {
            send(ex, 400, "application/json", "{\"error\":\"crop is required\"}");
            return;
        }

        String normalized = normalizeCrop(crop);
        if (normalized == null) {
            send(ex, 400, "application/json", "{\"error\":\"Unsupported crop\"}");
            return;
        }

        selectedCrop = normalized;
        Files.writeString(Paths.get(DATA_DIR, "selected_crop.txt"), selectedCrop);
        send(ex, 200, "application/json", "{\"crop\":\"" + escape(selectedCrop) + "\"}");
    }

    static void handleZones(HttpExchange ex) throws IOException {
        double m = latest.soilMoisture;
        String statusA = zoneStatus(m);
        String statusB = zoneStatus(Math.min(100, m + 8));
        String statusC = zoneStatus(Math.max(0, m - 7));

        String json = "["
                + zone("Zone A", "Clay Soil", "Rice", statusA)
                + "," + zone("Zone B", "Red Soil", "Groundnut", statusB)
                + "," + zone("Zone C", "Sandy Soil", "Cotton", statusC)
                + "]";
        send(ex, 200, "application/json", json);
    }

    static String zone(String zone, String soil, String crop, String status) {
        return String.format("{\"zone\":\"%s\",\"soil\":\"%s\",\"crop\":\"%s\",\"status\":\"%s\"}",
                escape(zone), escape(soil), escape(crop), escape(status));
    }

    static String zoneStatus(double moisture) {
        if (moisture < 30) return "Irrigation Required";
        if (moisture < 45) return "Monitor";
        return "Normal";
    }

    static String buildAlert(String soil, double rainfall, double temp, double humidity) {
        if (rainfall >= 20) return "Heavy rainfall detected - irrigation can be postponed.";
        if ("dry".equals(soil)) return "Low soil moisture - irrigation required soon.";
        if (temp >= 35) return "High temperature detected - monitor crop water stress.";
        if (humidity >= 85) return "High humidity - monitor for fungal disease conditions.";
        return "Field conditions are within the monitoring range.";
    }

    static String normalizeCrop(String crop) {
        for (String c : List.of("Rice", "Groundnut", "Cotton", "Maize")) {
            if (c.equalsIgnoreCase(crop.trim())) return c;
        }
        return null;
    }

    static void appendLog(SensorData d) {
        try {
            Path p = Paths.get(DATA_DIR, "sensor_log.csv");
            if (!Files.exists(p)) {
                Files.writeString(p, "timestamp,soil_moisture,temperature,humidity,rainfall\n");
            }
            String row = String.format(Locale.US, "%s,%.2f,%.2f,%.2f,%.2f\n",
                    d.timestamp, d.soilMoisture, d.temperature, d.humidity, d.rainfall);
            Files.writeString(p, row, StandardOpenOption.APPEND);
        } catch (IOException e) {
            System.out.println("Log error: " + e.getMessage());
        }
    }

    static Map<String, Double> parseJsonNumbers(String json) {
        Map<String, Double> map = new HashMap<>();
        String cleaned = json.replace("{", "").replace("}", "").replace("\"", "");
        for (String part : cleaned.split(",")) {
            String[] kv = part.split(":", 2);
            if (kv.length == 2) {
                try { map.put(kv[0].trim(), Double.parseDouble(kv[1].trim())); }
                catch (NumberFormatException ignored) {}
            }
        }
        return map;
    }

    static String parseJsonString(String json, String key) {
        String pattern = "\"" + key + "\"";
        int start = json.indexOf(pattern);
        if (start < 0) return null;
        int colon = json.indexOf(':', start + pattern.length());
        if (colon < 0) return null;
        int first = json.indexOf('"', colon + 1);
        if (first < 0) return null;
        int second = json.indexOf('"', first + 1);
        if (second < 0) return null;
        return json.substring(first + 1, second);
    }

    static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    static void send(HttpExchange ex, int code, String type, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", type + "; charset=utf-8");
        ex.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
    }

    static String escape(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    static class SensorData {
        double soilMoisture, temperature, humidity, rainfall;
        String timestamp;
        SensorData(double s, double t, double h, double r, String time) {
            soilMoisture=s; temperature=t; humidity=h; rainfall=r; timestamp=time;
        }
    }
}
