package com.openBilim.Users.Authorization;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.openBilim.LOGGER;
import com.openBilim.Users.UserDTO;

public class JWT_Util {

    private static final String AUTH_SERVICE_URL = "http://localhost:8000";
    private static final HttpClient httpClient = HttpClient.newHttpClient();
    private static final ObjectMapper objectMapper = new ObjectMapper();

    public static String createTokenWithClaims(String login, String role, String name, String group, String id) {
        LOGGER.info("Создание Токена пользователя через микросервис: " + id);
        try {
            // Формируем JSON с данными для токена
            ObjectNode payload = objectMapper.createObjectNode();
            payload.put("email", login);
            payload.put("role", role);
            payload.put("fio", name);
            payload.put("group", group);
            payload.put("userId", id);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(AUTH_SERVICE_URL + "/createToken"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                return response.body();
            }
        } catch (Exception e) {
            LOGGER.warning("Ошибка создания токена: " + e.getMessage());
        }
        return null;
    }

    public static String validateAndGetUserId(String token) {
        try {
            String json = fetchUserData(token);
            if (json != null && !json.equals("{}")) {
                JsonNode node = objectMapper.readTree(json);
                String id = node.get("userId").asText();
                LOGGER.info("Успешно валидирован пользователь " + id);
                return id;
            }
        } catch (Exception e) {
            LOGGER.warning("Ошибка валидации: " + e.getMessage());
        }
        return null;
    }

    public static String validate(String token) {
        try {
            String json = fetchUserData(token);
            if (json != null && !json.equals("{}")) {
                JsonNode node = objectMapper.readTree(json);
                LOGGER.info("Успешно валидирован пользователь " + node.get("userId").asText());
                return json; // Возвращаем JSON-строку с клеймами
            }
        } catch (Exception e) {
            LOGGER.warning("Ошибка валидации: " + e.getMessage());
        }
        return null;
    }

    public static String getJsonUserData(String token) {
        try {
            String json = fetchUserData(token);
            if (json != null && !json.equals("{}")) {
                JsonNode node = objectMapper.readTree(json);

                String name = node.get("fio").asText();
                String group = node.get("group").asText();
                String id = node.get("userId").asText();

                LOGGER.info("Успешно валидирован пользователь " + id);

                // Используем ваш существующий UserDTO
                UserDTO userDTO = new UserDTO(name, id, group);
                return objectMapper.writeValueAsString(userDTO);
            }
        } catch (Exception e) {
            LOGGER.warning("Ошибка валидации: " + e.getMessage());
        }
        return null;
    }

    // Вспомогательный метод для отправки токена в микросервис
    private static String fetchUserData(String token) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(AUTH_SERVICE_URL + "/getUserData"))
                .header("Content-Type", "text/plain")
                .POST(HttpRequest.BodyPublishers.ofString(token != null ? token : ""))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() == 200) {
            return response.body();
        }
        return null;
    }
}