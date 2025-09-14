package com.example.jarvis;
public class Result {
    public String intent;
    public float confidence;
    public String slotValue;

    public Result(String intent, float confidence, String slotValue) {
        this.intent = intent;
        this.confidence = confidence;
        this.slotValue = slotValue;
    }
}
