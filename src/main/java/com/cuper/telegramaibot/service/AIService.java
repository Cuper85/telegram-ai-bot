package com.cuper.telegramaibot.service;

import com.cuper.telegramaibot.entity.ChatMessage;

import java.util.List;

public interface AIService {

    String ask(List<ChatMessage> history);
}
