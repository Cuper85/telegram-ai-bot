package com.cuper.telegramaibot.service;

import com.cuper.telegramaibot.entity.ChatMessage;

import java.util.List;

public class EchoAiService implements AIService {

    @Override
    public String ask(List<ChatMessage> history) {

        StringBuilder response = new StringBuilder();

        response.append("История диалога:\n");

        for (ChatMessage message : history) {

            if (message.getRole() == ChatMessage.MessageRole.USER) {
                response.append("USER: ");
            } else {
                response.append("ASSISTANT: ");
            }

            response.append(message.getText());
            response.append("\n");
        }

        return response.toString();
    }
}
