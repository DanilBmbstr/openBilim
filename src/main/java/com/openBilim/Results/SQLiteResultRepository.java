package com.openBilim.Results;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class SQLiteResultRepository implements ResultRepository {

    // Путь к файлу БД (создастся в корне проекта)
    private static final String DB_URL = "jdbc:sqlite:results.db";

    public SQLiteResultRepository() {
        // При инициализации репозитория проверяем/создаем таблицу
        String createTableSQL = "CREATE TABLE IF NOT EXISTS student_results (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "user_id TEXT NOT NULL, " +
                "test_id TEXT NOT NULL, " +
                "score REAL NOT NULL, " +
                "max_score REAL NOT NULL, " +
                "timestamp DATETIME DEFAULT CURRENT_TIMESTAMP" +
                ");";

        try (Connection conn = DriverManager.getConnection(DB_URL);
             Statement stmt = conn.createStatement()) {
            stmt.execute(createTableSQL);
            System.out.println("SQLite база результатов инициализирована.");
        } catch (SQLException e) {
            System.err.println("Ошибка инициализации SQLite: " + e.getMessage());
        }
    }

    @Override
    public void saveResult(StudentTestResult result) {
        String insertSQL = "INSERT INTO student_results (user_id, test_id, score, max_score) VALUES (?, ?, ?, ?)";

        try (Connection conn = DriverManager.getConnection(DB_URL);
             PreparedStatement pstmt = conn.prepareStatement(insertSQL)) {

            pstmt.setString(1, result.getUserId());
            pstmt.setString(2, result.getTestId());
            pstmt.setFloat(3, result.getScore());
            pstmt.setFloat(4, result.getMaxScore());
            pstmt.executeUpdate();

            System.out.println("Результат сохранен в SQLite для пользователя: " + result.getUserId());
        } catch (SQLException e) {
            System.err.println("Ошибка при сохранении результата в SQLite: " + e.getMessage());
        }
    }

    @Override
    public List<StudentTestResult> getResultsByUserId(String userId) {
        List<StudentTestResult> results = new ArrayList<>();
        String selectSQL = "SELECT user_id, test_id, score, max_score FROM student_results WHERE user_id = ?";

        try (Connection conn = DriverManager.getConnection(DB_URL);
             PreparedStatement pstmt = conn.prepareStatement(selectSQL)) {

            pstmt.setString(1, userId);
            ResultSet rs = pstmt.executeQuery();

            while (rs.next()) {
                results.add(new StudentTestResult(
                        rs.getString("user_id"),
                        rs.getString("test_id"),
                        rs.getFloat("score"),
                        rs.getFloat("max_score")
                ));
            }
        } catch (SQLException e) {
            System.err.println("Ошибка при получении результатов из SQLite: " + e.getMessage());
        }
        return results;
    }

    @Override
    public List<StudentTestResult> getAllResults() {
        List<StudentTestResult> results = new ArrayList<>();
        String selectSQL = "SELECT user_id, test_id, score, max_score FROM student_results";

        try (Connection conn = DriverManager.getConnection(DB_URL);
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(selectSQL)) {

            while (rs.next()) {
                results.add(new StudentTestResult(
                        rs.getString("user_id"),
                        rs.getString("test_id"),
                        rs.getFloat("score"),
                        rs.getFloat("max_score")
                ));
            }
        } catch (SQLException e) {
            System.err.println("Ошибка при получении всех результатов из SQLite: " + e.getMessage());
        }
        return results;
    }
}