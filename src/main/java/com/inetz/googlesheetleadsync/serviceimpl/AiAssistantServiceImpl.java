
package com.inetz.googlesheetleadsync.serviceimpl;

import org.springframework.stereotype.Service;

import com.inetz.googlesheetleadsync.ai.GroqToolCallingService;
import com.inetz.googlesheetleadsync.service.AiAssistantService;

@Service
public class AiAssistantServiceImpl
        implements AiAssistantService {

    private final GroqToolCallingService groq;

    public AiAssistantServiceImpl(
            GroqToolCallingService groq) {

        this.groq = groq;
    }

    @Override
    public String askQuestion(String question) {

        try {

            return groq.ask(question);

        } catch (Exception ex) {

            System.err.println(
                "LMS AI error: " +
                ex.getClass().getSimpleName()
            );

            return "Unable to process the LMS question. " +
                   "Please check the AI service configuration.";
        }
    }
}
