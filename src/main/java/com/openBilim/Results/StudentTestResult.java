package com.openBilim.Results;

public class StudentTestResult {
    private String userId;
    private String testId;
    private float score;
    private float maxScore;

    public StudentTestResult(String userId, String testId, float score, float maxScore) {
        this.userId = userId;
        this.testId = testId;
        this.score = score;
        this.maxScore = maxScore;
    }

    public String getUserId() { return userId; }
    public String getTestId() { return testId; }
    public float getScore() { return score; }
    public float getMaxScore() { return maxScore; }
}