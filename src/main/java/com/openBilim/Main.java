package com.openBilim;

import static spark.Spark.after;
import static spark.Spark.before;
import static spark.Spark.options;
import static spark.Spark.port;

import java.util.List;

import com.openBilim.Utils.DBUtils;
import spark.Spark;
import spark.Filter;

import com.openBilim.HTTP_Handling.*;
import com.openBilim.Session_Handling.*;
import com.openBilim.Users.Authorization.*;
import com.openBilim.LOGGER;

class Main {

    public static void main(String[] args) {

        // Запуск сервера и настройка CORS
        port(Integer.parseInt(args[0]));
        spark.Spark.staticFiles.location("/public");
        try {
            options("/*", (request, response) -> {
                String accessControlRequestHeaders = request.headers("Access-Control-Request-Headers");
                if (accessControlRequestHeaders != null) {
                    response.header("Access-Control-Allow-Headers", accessControlRequestHeaders);
                }
                String accessControlRequestMethod = request.headers("Access-Control-Request-Method");
                if (accessControlRequestMethod != null) {
                    response.header("Access-Control-Allow-Methods", accessControlRequestMethod);
                }
                return "OK";
            });

            before((request, response) -> response.header("Access-Control-Allow-Origin", "*"));

            // Загрузка списков пользователей и тестов из БД
            Auth.userList = DBUtils.getUsers();
            List<Test> testList = DBUtils.getTests();

            // Инициализация остальных модулей
            Auth.auth();
            Auth.validate();
            Auth.validateAndGetJson();

            Router.getAvailableTests(testList);
            Router.getUnfinishedTests();
            Router.getStudentAnalytics(); // Инициализируем новый эндпоинт LLM
            SessionCreator.create(testList);

            LOGGER.info("Сервер успешно запущен на порте " + port());

        } catch (IllegalStateException e) {
            System.err.println("Failed to initialize server: " + e.getMessage());
        }
    }
}