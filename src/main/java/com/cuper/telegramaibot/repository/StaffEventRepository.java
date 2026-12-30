package com.cuper.telegramaibot.repository;

import com.cuper.telegramaibot.entity.StaffEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StaffEventRepository extends JpaRepository<StaffEvent, Long> {
    java.util.List<StaffEvent> findTop200ByOrderByIdDesc();
}
