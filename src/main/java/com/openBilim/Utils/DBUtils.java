package com.openBilim.Utils;

import com.openBilim.Session_Handling.Test;
import com.openBilim.Tasks.MultipleChoiceTask;
import com.openBilim.Tasks.SingleChoiceTask;
import com.openBilim.Tasks.TextTask;
import com.openBilim.Users.User;

import java.sql.*;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class DBUtils {
    // Укажите свои данные для подключения
    private static final String URL = "jdbc:postgresql://localhost:5432/openbilim";
    private static final String USER = "postgres";
    private static final String PASSWORD = "password";

    private static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }

    public static List<User> getUsers() {
        List<User> users = new ArrayList<>();
        String query = "SELECT login, full_name, group_name, email, password, role FROM users";

        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(query)) {

            while (rs.next()) {
                users.add(new User(
                        rs.getString("login"),
                        rs.getString("full_name"),
                        rs.getString("group_name"),
                        rs.getString("email"),
                        rs.getString("password"),
                        rs.getString("role")
                ));
            }
        } catch (SQLException e) {
            System.err.println("Ошибка при загрузке пользователей: " + e.getMessage());
        }
        return users;
    }

    public static List<Test> getTests() {
        List<Test> tests = new ArrayList<>();
        String testQuery = "SELECT id, subject, name FROM tests";

        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rsTest = stmt.executeQuery(testQuery)) {

            while (rsTest.next()) {
                String testId = rsTest.getString("id");
                Test test = new Test(
                        testId,
                        rsTest.getString("subject"),
                        rsTest.getString("name")
                );

                loadTasksForTest(conn, test, testId);
                tests.add(test);
            }
        } catch (SQLException e) {
            System.err.println("Ошибка при загрузке тестов: " + e.getMessage());
        }
        return tests;
    }

    private static void loadTasksForTest(Connection conn, Test test, String testId) throws SQLException {
        String taskQuery = "SELECT id, task_type, question, right_answer, score FROM tasks WHERE test_id = ?";
        try (PreparedStatement pstmt = conn.prepareStatement(taskQuery)) {
            pstmt.setString(1, testId);
            ResultSet rsTask = pstmt.executeQuery();

            while (rsTask.next()) {
                int taskId = rsTask.getInt("id");
                String type = rsTask.getString("task_type");
                String question = rsTask.getString("question");
                double score = rsTask.getDouble("score");

                if ("TEXT".equalsIgnoreCase(type)) {
                    String rightAnswer = rsTask.getString("right_answer");
                    test.pushTask(new TextTask(question, rightAnswer, score));
                } else if ("SINGLE".equalsIgnoreCase(type) || "MULTIPLE".equalsIgnoreCase(type)) {
                    loadChoiceTask(conn, test, taskId, type, question, score);
                }
            }
        }
    }

    private static void loadChoiceTask(Connection conn, Test test, int taskId, String type, String question, double score) throws SQLException {
        String optQuery = "SELECT option_text, is_correct FROM task_options WHERE task_id = ? ORDER BY order_idx";
        List<String> options = new ArrayList<>();
        Set<Integer> rightOptions = new HashSet<>();
        int rightSingleOption = 0;

        try (PreparedStatement pstmt = conn.prepareStatement(optQuery)) {
            pstmt.setInt(1, taskId);
            ResultSet rsOpt = pstmt.executeQuery();

            int index = 0;
            while (rsOpt.next()) {
                options.add(rsOpt.getString("option_text"));
                if (rsOpt.getBoolean("is_correct")) {
                    rightOptions.add(index);
                    rightSingleOption = index;
                }
                index++;
            }
        }

        if ("SINGLE".equalsIgnoreCase(type)) {
            test.pushTask(new SingleChoiceTask(question, options, rightSingleOption, score));
        } else {
            test.pushTask(new MultipleChoiceTask(question, options, rightOptions, score));
        }
    }
}