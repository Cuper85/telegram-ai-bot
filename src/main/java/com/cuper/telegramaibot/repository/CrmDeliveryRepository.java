package com.cuper.telegramaibot.repository;

import com.cuper.telegramaibot.entity.CrmDelivery;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CrmDeliveryRepository extends JpaRepository<CrmDelivery,String> {
    List<CrmDelivery> findTop100ByOrderBySentAtDesc();
}
