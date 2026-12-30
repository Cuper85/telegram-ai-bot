package com.cuper.telegramaibot.repository;

import com.cuper.telegramaibot.entity.TeamAccount;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TeamAccountRepository extends JpaRepository<TeamAccount, String> {
    java.util.List<TeamAccount> findByStaff(String staff);
}
