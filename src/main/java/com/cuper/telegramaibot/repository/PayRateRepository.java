package com.cuper.telegramaibot.repository;

import com.cuper.telegramaibot.entity.PayRate;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PayRateRepository extends JpaRepository<PayRate, Long> {
    java.util.List<PayRate> findByStaff(String staff);
    java.util.Optional<PayRate> findByStaffAndEffective(String staff, java.time.LocalDate effective);
}
