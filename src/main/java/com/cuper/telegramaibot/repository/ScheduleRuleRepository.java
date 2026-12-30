package com.cuper.telegramaibot.repository;

import com.cuper.telegramaibot.entity.ScheduleRule;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;

public interface ScheduleRuleRepository extends JpaRepository<ScheduleRule, Long> {
    List<ScheduleRule> findByFirstLessThanEqualAndLastGreaterThanEqual(LocalDate first, LocalDate last);
    List<ScheduleRule> findByStaff(String name);
}
