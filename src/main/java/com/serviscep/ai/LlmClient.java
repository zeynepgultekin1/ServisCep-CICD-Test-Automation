package com.serviscep.ai;

public interface LlmClient {

    String completeJson(String systemPrompt, String userPrompt);
}
