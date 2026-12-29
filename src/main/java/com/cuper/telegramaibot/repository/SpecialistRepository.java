package com.cuper.telegramaibot.repository;

import com.cuper.telegramaibot.entity.Specialist;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;

public interface SpecialistRepository extends JpaRepository<Specialist, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Specialist> findByNameInOrderByName(List<String> names);
}
