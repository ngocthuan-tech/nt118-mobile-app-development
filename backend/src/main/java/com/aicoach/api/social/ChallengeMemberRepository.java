package com.aicoach.api.social;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface ChallengeMemberRepository extends JpaRepository<ChallengeMember, String> {

    List<ChallengeMember> findByUserId(String userId);

    List<ChallengeMember> findByChallengeIdOrderByJoinedAtAsc(String challengeId);

    boolean existsByChallengeIdAndUserId(String challengeId, String userId);

    long countByChallengeId(String challengeId);

    /** Các thử thách người này tham gia mà chưa nhận thưởng hoàn thành. */
    List<ChallengeMember> findByUserIdAndRewardedAtIsNull(String userId);

    /**
     * Ghi dấu "đã thưởng" — chỉ thành công 1 lần cho mỗi (thử thách, thành viên).
     * Trả về 1 nếu lần gọi này giành được quyền thưởng, 0 nếu đã thưởng từ trước (kể cả bởi yêu cầu chạy song song:
     * PostgreSQL khoá dòng, yêu cầu đến sau kiểm tra lại điều kiện rewarded_at IS NULL và không đổi dòng nào).
     */
    @Modifying(flushAutomatically = true)
    @Query("update ChallengeMember m set m.rewardXp = :xp, m.rewardedAt = :now "
            + "where m.challengeId = :challengeId and m.userId = :userId and m.rewardedAt is null")
    int claimReward(@Param("challengeId") String challengeId, @Param("userId") String userId,
                    @Param("xp") int xp, @Param("now") Instant now);
}
