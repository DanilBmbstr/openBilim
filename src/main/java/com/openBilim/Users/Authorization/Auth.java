package com.openBilim.Users.Authorization;

import static spark.Spark.post;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.openBilim.Users.User;

public class Auth {

    // Возвращаем userList для обратной совместимости со старым кодом
    public static List<User> userList = new ArrayList<>();

    private static final String AUTH_SERVICE_URL = "http://localhost:8000";
    private static final HttpClient httpClient = HttpClient.newHttpClient();

    // Метод для загрузки пользователей из микросервиса авторизации
    public static void loadUsers() {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(AUTH_SERVICE_URL + "/users"))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            ObjectMapper mapper = new ObjectMapper();
            // Игнорируем неизвестные поля (например, если Python пришлет лишнее)
            mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

            userList = mapper.readValue(response.body(), new TypeReference<List<User>>(){});
            System.out.println("Успешно загружено " + userList.size() + " пользователей из auth-service.");
        } catch (Exception e) {
            System.err.println("Ошибка при загрузке пользователей из auth-service: " + e.getMessage());
        }
    }

    public static synchronized void auth() {
        post("/auth", (spark.Request req, spark.Response res) -> {
            return forwardRequest("/auth", req.body());
        });
    }

    public static synchronized void validate() {
        post("/validate", (spark.Request req, spark.Response res) -> {
            return forwardRequest("/validate", req.body());
        });
    }

    public static synchronized void validateAndGetJson() {
        post("/getUserData", (spark.Request req, spark.Response res) -> {
            res.type("application/json");
            return forwardRequest("/getUserData", req.body());
        });
    }

    private static String forwardRequest(String path, String body) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(AUTH_SERVICE_URL + path))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body != null ? body : ""))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            return response.body();
        } catch (Exception e) {
            e.printStackTrace();
            return "Error: Could not connect to Auth Service";
        }
    }
}