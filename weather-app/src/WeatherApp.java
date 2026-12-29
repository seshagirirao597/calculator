import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class WeatherApp {
    private static final int PORT = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final Path WEB_ROOT = Path.of("web").toAbsolutePath().normalize();

    public static void main(String[] args) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);
        server.createContext("/", WeatherApp::handle);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.start();
        System.out.println("Weather application running at http://localhost:" + PORT);
    }

    private static void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        try {
            if (path.equals("/api/weather")) {
                handleWeather(exchange);
            } else {
                serveStatic(exchange, path);
            }
        } catch (Exception exception) {
            sendJson(exchange, 500, "{\"error\":\"Unable to load weather data.\"}");
        }
    }

    private static void handleWeather(HttpExchange exchange) throws IOException {
        String query = queryValue(exchange.getRequestURI(), "q");
        if (query.isBlank()) {
            sendJson(exchange, 400, "{\"error\":\"Enter a city name.\"}");
            return;
        }

        try {
            String encoded = URLEncoder.encode(query, StandardCharsets.UTF_8);
            String geoJson = get("https://geocoding-api.open-meteo.com/v1/search?name=" + encoded
                    + "&count=1&language=en&format=json");
            GeoLocation location = parseLocation(geoJson);
            if (location == null) {
                sendJson(exchange, 404, "{\"error\":\"City not found. Try another location.\"}");
                return;
            }

            String forecastUrl = "https://api.open-meteo.com/v1/forecast"
                    + "?latitude=" + location.latitude
                    + "&longitude=" + location.longitude
                    + "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,"
                    + "precipitation,weather_code,wind_speed_10m,wind_direction_10m"
                    + "&daily=weather_code,temperature_2m_max,temperature_2m_min,"
                    + "precipitation_probability_max,sunrise,sunset"
                    + "&timezone=auto&forecast_days=5";
            String forecastJson = get(forecastUrl);
            sendJson(exchange, 200, buildForecast(location, forecastJson));
        } catch (IOException | InterruptedException exception) {
            if (exception instanceof InterruptedException) Thread.currentThread().interrupt();
            sendJson(exchange, 502, "{\"error\":\"Weather service is temporarily unavailable.\"}");
        }
    }

    private static void serveStatic(HttpExchange exchange, String path) throws IOException {
        if (path.equals("/")) path = "/index.html";
        Path file = WEB_ROOT.resolve(path.substring(1)).normalize();
        if (!file.startsWith(WEB_ROOT) || !Files.isRegularFile(file)) {
            sendText(exchange, 404, "Not found", "text/plain");
            return;
        }

        String contentType = path.endsWith(".css") ? "text/css"
                : path.endsWith(".js") ? "application/javascript"
                : path.endsWith(".html") ? "text/html"
                : "application/octet-stream";
        byte[] body = Files.readAllBytes(file);
        exchange.getResponseHeaders().set("Content-Type", contentType + "; charset=utf-8");
        exchange.sendResponseHeaders(200, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }

    private static String get(String url) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .header("Accept", "application/json")
                .header("User-Agent", "JavaWeatherApp/1.0")
                .GET()
                .build();
        HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new IOException("Weather API returned " + response.statusCode());
        return response.body();
    }

    private static GeoLocation parseLocation(String json) {
        String name = stringField(json, "name");
        if (name == null) return null;
        String latitude = numberField(json, "latitude");
        String longitude = numberField(json, "longitude");
        if (latitude == null || longitude == null) return null;
        return new GeoLocation(name, stringField(json, "admin1"), stringField(json, "country"),
                latitude, longitude);
    }

    private static String buildForecast(GeoLocation location, String json) {
        StringBuilder result = new StringBuilder("{");
        appendJson(result, "location", location.name);
        appendJson(result, "region", location.region);
        appendJson(result, "country", location.country);
        appendJson(result, "temperature", numberField(json, "temperature_2m"));
        appendJson(result, "feelsLike", numberField(json, "apparent_temperature"));
        appendJson(result, "humidity", numberField(json, "relative_humidity_2m"));
        appendJson(result, "precipitation", numberField(json, "precipitation"));
        appendJson(result, "windSpeed", numberField(json, "wind_speed_10m"));
        appendJson(result, "windDirection", numberField(json, "wind_direction_10m"));
        appendJson(result, "weatherCode", numberField(json, "weather_code"));
        appendJson(result, "isDay", numberField(json, "is_day"));

        result.setLength(result.length() - 1);
        result.append(",\"daily\":[");
        List<String> codes = numberArray(json, "weather_code");
        List<String> max = numberArray(json, "temperature_2m_max");
        List<String> min = numberArray(json, "temperature_2m_min");
        List<String> rain = numberArray(json, "precipitation_probability_max");
        List<String> dates = stringArray(json, "time");
        int count = Math.min(dates.size(), Math.min(codes.size(), Math.min(max.size(), min.size())));
        for (int i = 0; i < count; i++) {
            if (i > 0) result.append(',');
            result.append("{");
            appendJson(result, "date", dates.get(i));
            appendJson(result, "code", codes.get(i));
            appendJson(result, "max", max.get(i));
            appendJson(result, "min", min.get(i));
            appendJson(result, "rain", i < rain.size() ? rain.get(i) : "0");
            result.setLength(result.length() - 1);
            result.append("}");
        }
        result.append("]}");
        return result.toString();
    }

    private static String stringField(String json, String field) {
        Matcher matcher = Pattern.compile("\"" + Pattern.quote(field) + "\"\\s*:\\s*\"([^\"]*)\"")
                .matcher(json);
        return matcher.find() ? matcher.group(1) : null;
    }

    private static String numberField(String json, String field) {
        Matcher matcher = Pattern.compile("\"" + Pattern.quote(field) + "\"\\s*:\\s*(-?[0-9]+(?:\\.[0-9]+)?)")
                .matcher(json);
        return matcher.find() ? matcher.group(1) : "0";
    }

    private static List<String> numberArray(String json, String field) {
        Pattern pattern = Pattern.compile("\"" + Pattern.quote(field) + "\"\\s*:\\s*\\[([^\\]]*)]");
        Matcher matcher = pattern.matcher(json);
        if (!matcher.find()) return List.of();
        List<String> values = new ArrayList<>();
        Matcher valueMatcher = Pattern.compile("-?[0-9]+(?:\\.[0-9]+)?").matcher(matcher.group(1));
        while (valueMatcher.find()) values.add(valueMatcher.group());
        return values;
    }

    private static List<String> stringArray(String json, String field) {
        Pattern pattern = Pattern.compile("\"" + Pattern.quote(field) + "\"\\s*:\\s*\\[([^\\]]*)]");
        Matcher matcher = pattern.matcher(json);
        if (!matcher.find()) return List.of();
        List<String> values = new ArrayList<>();
        Matcher valueMatcher = Pattern.compile("\"([^\"]*)\"").matcher(matcher.group(1));
        while (valueMatcher.find()) values.add(valueMatcher.group(1));
        return values;
    }

    private static void appendJson(StringBuilder json, String key, String value) {
        json.append("\"").append(key).append("\":").append(value == null
                ? "null"
                : "\"" + escape(value) + "\"").append(",");
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }

    private static String queryValue(URI uri, String key) {
        for (String pair : uri.getRawQuery() == null ? new String[0] : uri.getRawQuery().split("&")) {
            String[] parts = pair.split("=", 2);
            if (parts.length == 2 && parts[0].equals(key)) {
                return java.net.URLDecoder.decode(parts[1], StandardCharsets.UTF_8);
            }
        }
        return "";
    }

    private static void sendJson(HttpExchange exchange, int status, String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }

    private static void sendText(HttpExchange exchange, int status, String text, String type) throws IOException {
        byte[] body = text.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", type + "; charset=utf-8");
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }

    private record GeoLocation(String name, String region, String country,
                               String latitude, String longitude) {}
}
