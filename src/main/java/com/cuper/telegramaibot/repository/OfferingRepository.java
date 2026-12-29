package com.cuper.telegramaibot.repository;

import com.cuper.telegramaibot.entity.Offering;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface OfferingRepository extends JpaRepository<Offering, Long> {
    Optional<Offering> findByName(String name);
    List<Offering> findAllByOrderById();
}
