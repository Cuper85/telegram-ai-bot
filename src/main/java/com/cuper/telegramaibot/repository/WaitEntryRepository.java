package com.cuper.telegramaibot.repository;

import com.cuper.telegramaibot.entity.WaitEntry;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import java.time.Instant;
import java.util.*;

public interface WaitEntryRepository extends JpaRepository<WaitEntry, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<WaitEntry> findLockedById(Long id);
    boolean existsByState(WaitEntry.State state);
    List<WaitEntry> findByStateOrderById(WaitEntry.State state);
    List<WaitEntry> findTop20BySendAtLessThanEqualOrderBySendAt(Instant instant);
}
