package com.cuper.telegramaibot.service;

import com.cuper.telegramaibot.entity.BotUser;
import com.cuper.telegramaibot.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Optional;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public Optional<BotUser> findByTelegramId(Long telegramId) {
        return userRepository.findByTelegramId(telegramId);
    }

    public BotUser save(BotUser user) {
        return userRepository.save(user);
    }

    public BotUser registerOrUpdateUser(
            Long telegramId,
            String username,
            String firstName,
            String lastName,
            String languageCode) {

        BotUser user = userRepository.findByTelegramId(telegramId).orElse(null);

//      User user = userRepository.findByTelegramId(telegramId).orElseGet(User::new);                   -      потом позже можно будет так поменять


        if (user == null) {
            user = new BotUser();
            user.setTelegramId(telegramId);
        }
        user.setUsername(username);
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setLanguageCode(languageCode);

        user.setLastActivity(LocalDateTime.now());

        return userRepository.save(user);
    }
}



