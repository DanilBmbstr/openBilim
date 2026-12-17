package com.openBilim.Results;

import java.util.List;

public interface ResultRepository {
    void saveResult(StudentTestResult result);
    List<StudentTestResult> getResultsByUserId(String userId);
    List<StudentTestResult> getAllResults();
}