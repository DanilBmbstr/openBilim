package com.openBilim.HTTP_Handling;

import static spark.Spark.before;
import static spark.Spark.get;
import static spark.Spark.options;
import static spark.Spark.post;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.function.Consumer;

import spark.Spark;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.openBilim.LOGGER;
import com.openBilim.Session_Handling.AvailableTests;
import com.openBilim.Session_Handling.SessionCreator;
import com.openBilim.Session_Handling.SessionDTO;
import com.openBilim.Session_Handling.Test;
import com.openBilim.Session_Handling.TestDTO;
import com.openBilim.Session_Handling.UnstartedTestDTO;
import com.openBilim.Tasks.*;

import com.openBilim.Users.Authorization.JWT_Util;
import com.openBilim.Results.ResultRepository;
import com.openBilim.Results.SQLiteResultRepository;
import com.openBilim.Results.StudentTestResult;

public class Router {

    // Используем SQLite хранилище
    public static ResultRepository resultRepository = new SQLiteResultRepository();

    // ==========================================
    // НОВЫЙ ЭНДПОИНТ: АНАЛИТИКА ОТ LLM
    // ==========================================
    public static synchronized void getStudentAnalytics() {
        unmap("/getStudentAnalytics");
        post("/getStudentAnalytics", (req, res) -> {

            // 1. Валидация токена и получение ID пользователя
            String userId = JWT_Util.validateAndGetUserId(req.body());
            if (userId == null) {
                res.status(401);
                return "Invalid Token";
            }

            // 2. Получение результатов из SQLite
            List<StudentTestResult> results = resultRepository.getResultsByUserId(userId);

            // Если тестов еще нет, возвращаем дефолтное сообщение, не дергая нейросеть
            if (results == null || results.isEmpty()) {
                return "У тебя пока нет завершенных тестов. Пройди парочку, чтобы получить совет от наставника!";
            }

            // 3. Формируем промпт для LLM
            StringBuilder promptBuilder = new StringBuilder("Результаты тестов ученика:\n");
            for (StudentTestResult r : results) {
                promptBuilder.append("Тест ID '").append(r.getTestId())
                        .append("': ").append(r.getScore())
                        .append(" из ").append(r.getMaxScore()).append(" баллов.\n");
            }

            // 4. Отправляем запрос к Ollama
            try {
                ObjectMapper mapper = new ObjectMapper();
                ObjectNode payload = mapper.createObjectNode();
                payload.put("model", "student-advisor");
                payload.put("prompt", promptBuilder.toString());
                payload.put("stream", false);

                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create("http://localhost:11434/api/generate"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
                        .build();

                HttpClient client = HttpClient.newHttpClient();
                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

                if (response.statusCode() == 200) {
                    JsonNode responseNode = mapper.readTree(response.body());
                    return responseNode.get("response").asText();
                } else {
                    LOGGER.warning("Ollama вернула статус: " + response.statusCode());
                    return "Сервис аналитики временно перегружен. Попробуй позже.";
                }
            } catch (Exception e) {
                LOGGER.warning("Ошибка при обращении к Ollama: " + e.getMessage());
                return "Не удалось связаться с нейросетью-наставником.";
            }
        });
    }

    public static synchronized void getAvailableTests(List<Test> testsList){
        unmap("/getAvailableTests");
        AvailableTests result = new AvailableTests();
        post("/getAvailableTests", (spark.Request req, spark.Response res) -> {
            ObjectMapper objectMapper = new ObjectMapper();
            if (JWT_Util.validate(req.body()) != null){
                result.tests = new UnstartedTestDTO[testsList.size()];
                for(int i = 0; i < testsList.size(); i++)
                {
                    result.tests[i] = new UnstartedTestDTO(testsList.get(i).getSubject(),testsList.get(i).getName(), testsList.get(i).getTasksNumber(), testsList.get(i).getId());
                }
                return objectMapper.writeValueAsString(result);}
            else {return "Invalid Token";}

        });
    }

    public static synchronized void getUnfinishedTests(){
        unmap("/getUnfinishedTests");
        post("/getUnfinishedTests", (req, res) -> {
            if (JWT_Util.validate(req.body()) != null){
                for(int i = 0; i < SessionCreator.sessionList.size(); ++i)
                {
                    if(SessionCreator.sessionList.get(i).isFinished() == false)
                    {
                        if(SessionCreator.sessionList.get(i).getUserId().equals(JWT_Util.validateAndGetUserId(req.body())) ){
                            LOGGER.info(JWT_Util.validateAndGetUserId(req.body()) + " Продолжил прохождение теста на сессии " +SessionCreator.sessionList.get(i).getUserId());

                            ObjectMapper objectMapper = new ObjectMapper();
                            TestDTO result = new TestDTO(SessionCreator.sessionList.get(i).getTest().getSubject(),SessionCreator.sessionList.get(i).getTest().getName(), SessionCreator.sessionList.get(i).getTest().getTasksNumber(),SessionCreator.sessionList.get(i).get_id());
                            return objectMapper.writeValueAsString(result);}
                    }
                }
                return "No unfinished sessions!";
            }

            else {return "Invalid Token";}
        });
    }

    public synchronized void sendNewTask(Task task, String session_id) {
        unmap("/" + session_id + "/getTask");
        if (task != null) {
            get("/" + session_id + "/getTask", (req, res) -> {
                ObjectMapper taskMapper = new ObjectMapper();
                String json = null;
                if (task.getClass() == MultipleChoiceTask.class) {
                    ChoiseTaskDTO dto = new ChoiseTaskDTO("MultipleChoise", task.getTaskText(), task.getOptions());
                    json = taskMapper.writeValueAsString(dto);
                }
                else if(task.getClass() == SingleChoiceTask.class){
                    ChoiseTaskDTO dto = new ChoiseTaskDTO("SingleChoise", task.getTaskText(), task.getOptions());
                    json = taskMapper.writeValueAsString(dto);
                }
                else if (task.getClass() == TextTask.class) {
                    TextTaskDTO dto = new TextTaskDTO(task.getTaskText());
                    json = taskMapper.writeValueAsString(dto);
                }
                return json;
            });
        } else {
            get("/" + session_id + "/getTask", (req, res) -> {
                return "Тест окончен";
            });
        }
    }

    public synchronized void sendTestResults(String session_id, List<AnswerData> answers, float score) {
        unmap("/" + session_id + "/getTask");
        get("/" + session_id + "/getTask", (req, res) -> {

            var currentSession = SessionCreator.getExistingSession(session_id);
            float maxScore = (float)currentSession.getTest().getMaxScore();
            String userId = currentSession.getUserId();
            String testId = currentSession.getTest().getId();

            StudentTestResult result = new StudentTestResult(userId, testId, score, maxScore);
            resultRepository.saveResult(result);

            TestResultDTO dto = new TestResultDTO(score, maxScore);
            ObjectMapper mapper = new ObjectMapper();

            SessionCreator.sessionList.removeIf(session -> session.get_id().equals(session_id));

            return mapper.writeValueAsString(dto);
        });
    }

    public synchronized void handleTextAnswer(String session_id, String user_id, TextTask task,
                                              Consumer<AnswerData> resultCallback) {

        unmap("/" + session_id + "/textAns/ans");
        unmap("/" + session_id + "/singleChoise/ans");
        unmap("/" + session_id + "/multiChoise/ans");

        post("/" + session_id + "/textAns/ans", (spark.Request req, spark.Response res) -> {

            ObjectMapper objectMapper = new ObjectMapper();
            AnswerRequest answer = objectMapper.readValue(req.body(), AnswerRequest.class);
            boolean eval;

            task.answer = answer.getAnswer();

            if (JWT_Util.validateAndGetUserId(answer.getUserToken()).equals(user_id)) {
                eval = task.validate();
                resultCallback.accept(new AnswerData(JWT_Util.validateAndGetUserId(answer.getUserToken()), answer.answer, eval));
                return (String.valueOf(eval));
            } else {
                resultCallback.accept(new AnswerData(null, "Wrong user", false));
                return "Error: Wrong session";
            }
        });
    }

    public synchronized void handleSingleChoiseAnswer(String session_id, String user_id, SingleChoiceTask task,
                                                      Consumer<AnswerData> resultCallback) {
        unmap("/" + session_id + "/textAns/ans");
        unmap("/" + session_id + "/singleChoise/ans");
        unmap("/" + session_id + "/multiChoise/ans");

        post("/" + session_id + "/singleChoise/ans", (spark.Request req, spark.Response res) -> {
            ObjectMapper objectMapper = new ObjectMapper();
            AnswerRequest answer = objectMapper.readValue(req.body(), AnswerRequest.class);
            boolean eval;
            task.selectedOption = answer.getAnswer();
            if (JWT_Util.validateAndGetUserId(answer.getUserToken()).equals(user_id)) {
                eval = task.validate();
                resultCallback.accept(new AnswerData(JWT_Util.validateAndGetUserId(answer.getUserToken()), answer.answer, eval));
                return (String.valueOf(eval));
            } else {
                resultCallback.accept(null);
                return "Error: Wrong session";
            }
        });
    }

    public synchronized void handleMultipleChoiseAnswer(String session_id, String user_id, MultipleChoiceTask task,
                                                        Consumer<AnswerData> resultCallback) {
        unmap("/" + session_id + "/textAns/ans");
        unmap("/" + session_id + "/singleChoise/ans");
        unmap("/" + session_id + "/multiChoise/ans");

        post("/" + session_id + "/multiChoise/ans", (spark.Request req, spark.Response res) -> {

            ObjectMapper objectMapper = new ObjectMapper();
            AnswerRequest answer = objectMapper.readValue(req.body(), AnswerRequest.class);
            boolean eval;

            task.selectedOptions = AnswerRequest.parceMultipleChoise(answer.answer);

            if (JWT_Util.validateAndGetUserId(answer.getUserToken()).equals(user_id)) {
                eval = task.validate();
                resultCallback.accept(new AnswerData(JWT_Util.validateAndGetUserId(answer.getUserToken()), answer.answer, eval));
                return (String.valueOf(eval));
            } else {
                resultCallback.accept(null);
                return "Error: Wrong session";
            }
        });
    }

    private static void unmap(String path){
        Spark.unmap(path);
        options("/*",
                (request, response) -> {

                    String accessControlRequestHeaders = request
                            .headers("Access-Control-Request-Headers");
                    if (accessControlRequestHeaders != null) {
                        response.header("Access-Control-Allow-Headers",
                                accessControlRequestHeaders);
                    }

                    String accessControlRequestMethod = request
                            .headers("Access-Control-Request-Method");
                    if (accessControlRequestMethod != null) {
                        response.header("Access-Control-Allow-Methods",
                                accessControlRequestMethod);
                    }

                    return "OK";
                });

        before((request, response) -> response.header("Access-Control-Allow-Origin", "*"));
    }
}