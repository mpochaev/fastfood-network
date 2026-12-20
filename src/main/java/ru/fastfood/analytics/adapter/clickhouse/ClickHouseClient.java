package ru.fastfood.analytics.adapter.clickhouse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Простой клиент HTTP-интерфейса ClickHouse (порт 8123). Драйвер JDBC не нужен.
 */
@Component
public class ClickHouseClient {

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final String url;
    private final String database;
    private final String user;
    private final String password;

    public ClickHouseClient(@Value("${fastfood.clickhouse.url}") String url,
                            @Value("${fastfood.clickhouse.database}") String database,
                            @Value("${fastfood.clickhouse.user}") String user,
                            @Value("${fastfood.clickhouse.password}") String password) {
        this.url = url;
        this.database = database;
        this.user = user;
        this.password = password;
    }

    /**
     * Выполнить запрос. Параметры передаются как param_имя и подставляются в SQL вида {имя:Тип}.
     */
    public String query(String sql, Map<String, String> params) {
        return send(sql, params, null);
    }

    /** Вставка строк в формате JSONEachRow. */
    public void insertJson(String table, String jsonRows) {
        send("INSERT INTO " + table + " FORMAT JSONEachRow", Map.of(), jsonRows);
    }

    private String send(String sql, Map<String, String> params, String body) {
        String query = "database=" + enc(database) + "&date_time_input_format=best_effort"
                + params.entrySet().stream().map(e -> "&param_" + e.getKey() + "=" + enc(e.getValue())).collect(Collectors.joining());
        HttpRequest.Builder request = HttpRequest.newBuilder()
                .timeout(Duration.ofSeconds(5))
                .header("X-ClickHouse-User", user)
                .header("X-ClickHouse-Key", password);
        if (body == null) {
            request.uri(URI.create(url + "/?" + query)).POST(HttpRequest.BodyPublishers.ofString(sql));
        } else {
            request.uri(URI.create(url + "/?" + query + "&query=" + enc(sql))).POST(HttpRequest.BodyPublishers.ofString(body));
        }
        try {
            HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new AnalyticsUnavailableException("ClickHouse вернул ошибку " + response.statusCode() + ": " + response.body().trim());
            }
            return response.body();
        } catch (IOException e) {
            throw new AnalyticsUnavailableException("ClickHouse недоступен: " + e.getClass().getSimpleName());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AnalyticsUnavailableException("Запрос к ClickHouse прерван");
        }
    }

    private static String enc(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
