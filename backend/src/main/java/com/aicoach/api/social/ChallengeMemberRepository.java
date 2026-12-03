package com.aicoach.api.social;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ChallengeMemberRepository extends JpaRepository<ChallengeMember, String> {

    List<ChallengeMember> findByUserId(String userId);

    List<ChallengeMember> findByChallengeIdOrderByJoinedAtAsc(String challengeId);

    @org.springframework.data.jpa.repository.Query("""
            select m from ChallengeMember m, Challenge c where m.challengeId = c.id
            and m.userId = :userId and m.rewardXp = 0 and c.exerciseId = :exerciseId
            and :day between c.startDate and c.endDate
            """)
    List<ChallengeMember> eligible(String userId, String exerciseId, java.time.LocalDate day);

    boolean existsByChallengeIdAndUserId(String challengeId, String userId);

    long countByChallengeId(String challengeId);
}
