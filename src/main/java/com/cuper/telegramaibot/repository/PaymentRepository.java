package com.cuper.telegramaibot.repository;

import com.cuper.telegramaibot.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    List<Payment> findByAccountIn(java.util.Collection<Long> accounts);
    List<Payment> findByAccountOrderById(long account);
}
