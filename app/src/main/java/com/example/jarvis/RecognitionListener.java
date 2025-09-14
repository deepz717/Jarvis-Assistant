package com.example.jarvis;

public interface RecognitionListener {
    void onPartialResult(String hypothesis);
    void onResult(String hypothesis);
    void onFinalResult(String hypothesis);
    void onError(Exception exception);
    void onTimeout();
}
