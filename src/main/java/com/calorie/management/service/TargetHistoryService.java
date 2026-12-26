package com.calorie.management.service;

import com.calorie.management.dto.UserTargetResponse;
import com.calorie.management.entity.User;
import com.calorie.management.entity.UserTarget;
import com.calorie.management.entity.UserTargetHistory;
import com.calorie.management.repository.UserTargetHistoryRepository;
import com.calorie.management.repository.UserTargetRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TargetHistoryService {

    private final UserTargetHistoryRepository historyRepository;
    private final UserTargetRepository targetRepository;

    /** Upserts a snapshot of the user's computed targets for the given effective date. */
    @Transactional
    public UserTargetHistory snapshot(User user, UserTarget target, LocalDate effectiveDate) {
        UserTargetHistory row = historyRepository
                .findByUserIdAndEffectiveDate(user.getId(), effectiveDate)
                .orElseGet(() -> UserTargetHistory.builder()
                        .user(user)
                        .effectiveDate(effectiveDate)
                        .build());

        row.setTargetCalories(target.getTargetCalories());
        row.setTargetProteinGrams(target.getTargetProteinGrams());
        row.setTargetCarbsGrams(target.getTargetCarbsGrams());
        row.setTargetFatGrams(target.getTargetFatGrams());
        row.setTargetFiberGrams(target.getTargetFiberGrams());
        row.setTargetWaterMl(target.getTargetWaterMl());
        row.setBmr(target.getBmr());
        row.setTdee(target.getTdee());

        return historyRepository.save(row);
    }

    /**
     * Resolves the target that was active on {@code date}.
     * Falls back to current {@code user_targets} when {@code date} precedes the earliest snapshot.
     */
    @Transactional(readOnly = true)
    public UserTargetResponse resolveForDate(UUID userId, LocalDate date) {
        return historyRepository
                .findFirstByUserIdAndEffectiveDateLessThanEqualOrderByEffectiveDateDesc(userId, date)
                .map(h -> new UserTargetResponse(
                        h.getTargetCalories(),
                        h.getTargetProteinGrams(),
                        h.getTargetCarbsGrams(),
                        h.getTargetFatGrams(),
                        h.getTargetFiberGrams(),
                        h.getTargetWaterMl()
                ))
                .or(() -> targetRepository.findById(userId)
                        .map(t -> new UserTargetResponse(
                                t.getTargetCalories(),
                                t.getTargetProteinGrams(),
                                t.getTargetCarbsGrams(),
                                t.getTargetFatGrams(),
                                t.getTargetFiberGrams(),
                                t.getTargetWaterMl()
                        )))
                .orElse(null);
    }
}
