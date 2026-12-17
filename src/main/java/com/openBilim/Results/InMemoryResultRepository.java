package com.openBilim.Results;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class InMemoryResultRepository implements ResultRepository {
    // Используем список для хранения в оперативной памяти
    private final List<StudentTestResult> results = new ArrayList<>();

    @Override
    public synchronized void saveResult(StudentTestResult result) {
        results.add(result);
        System.out.println("Сохранен результат для пользователя: " + result.getUserId() +
                " по тесту: " + result.getTestId() +
                " (Балл: " + result.getScore() + "/" + result.getMaxScore() + ")");
    }

    @Override
    public synchronized List<StudentTestResult> getResultsByUserId(String userId) {
        return results.stream()
                .filter(r -> r.getUserId().equals(userId))
                .collect(Collectors.toList());
    }

    @Override
    public synchronized List<StudentTestResult> getAllResults() {
        return new ArrayList<>(results); // Возвращаем копию списка
    }
}