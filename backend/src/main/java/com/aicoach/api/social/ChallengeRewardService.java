package com.aicoach.api.social;

import com.aicoach.api.common.VnTime;
import com.aicoach.api.progress.ProgressService;
import com.aicoach.api.session.WorkoutSessionRepository;
import com.aicoach.api.user.UserAccount;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Thưởng XP khi một thành viên hoàn thành thử thách (đạt mục tiêu ở ĐỦ mọi ngày của thử thách).
 *
 * Quy tắc:
 *  - Mỗi thành viên được xét độc lập; mỗi (thử thách, thành viên) chỉ thưởng 1 lần {@link #REWARD_XP} XP.
 *  - Dùng lại đúng luật tiến độ của {@link ChallengeProgress}: cùng bài, trong khoảng ngày của thử thách
 *    (giờ Việt Nam), cộng số lần ĐÚNG theo ngày (bài tính giây như Plank: số giây giữ đúng).
 *  - Được gọi ngay sau khi lưu buổi tập, TRONG CÙNG giao dịch: ghi dấu đã thưởng và cộng XP cùng thành công
 *    hoặc cùng huỷ. Chống cộng trùng bằng {@link ChallengeMemberRepository#claimReward} (UPDATE có điều kiện).
 *  - XP thưởng vào totalXp (bảng Toàn quốc, danh hiệu) và weeklyXp của tuần nhận thưởng; bảng xếp hạng
 *    TRONG thử thách vẫn theo số lần / giây đúng.
 */
@Service
public class ChallengeRewardService {

    public static final int REWARD_XP = 100;

    private final ChallengeRepository challenges;
    private final ChallengeMemberRepository members;
    private final WorkoutSessionRepository sessions;
    private final ProgressService progress;
    private final NotificationService notifications;
    private final Clock clock;

    public ChallengeRewardService(ChallengeRepository challenges, ChallengeMemberRepository members,
                                  WorkoutSessionRepository sessions, ProgressService progress,
                                  NotificationService notifications, Clock clock) {
        this.challenges = challenges;
        this.members = members;
        this.sessions = sessions;
        this.progress = progress;
        this.notifications = notifications;
        this.clock = clock;
    }

    /**
     * Xét thưởng cho các thử thách liên quan tới buổi tập vừa lưu (cùng bài, ngày tập nằm trong thử thách,
     * người này chưa được thưởng). Trả về tổng XP thưởng vừa cộng (0 nếu không có).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public long rewardCompleted(UserAccount user, String exerciseId, Instant sessionStartedAt) {
        List<String> pendingIds = members.findByUserIdAndRewardedAtIsNull(user.getId()).stream()
                .map(ChallengeMember::getChallengeId).toList();
        if (pendingIds.isEmpty()) return 0;

        LocalDate day = VnTime.dateOf(sessionStartedAt);
        LocalDate today = VnTime.today(clock);
        long awarded = 0;
        for (Challenge c : challenges.findByIdIn(pendingIds)) {
            if (!c.getExerciseId().equals(exerciseId)
                    || day.isBefore(c.getStartDate()) || day.isAfter(c.getEndDate())) {
                continue;
            }
            if (!hasCompleted(c, user.getId(), today)) continue;
            // Chỉ yêu cầu nào đổi được dòng (rewarded_at đang NULL) mới được cộng XP
            if (members.claimReward(c.getId(), user.getId(), REWARD_XP, clock.instant()) != 1) continue;
            progress.applyBonus(user, REWARD_XP);
            notifications.create(user.getId(), Notification.CHALLENGE_DONE,
                    "Hoàn thành thử thách: +" + REWARD_XP + " XP",
                    "“" + c.getTitle() + "” • bạn đã đạt mục tiêu đủ " + c.getDays() + "/" + c.getDays() + " ngày",
                    c.getId());
            awarded += REWARD_XP;
        }
        return awarded;
    }

    private boolean hasCompleted(Challenge c, String userId, LocalDate today) {
        Instant from = VnTime.startOf(c.getStartDate());
        Instant to = VnTime.startOf(c.getEndDate().plusDays(1));
        List<ChallengeProgress.Point> points = sessions
                .findByUserIdInAndExerciseIdAndStartedAtGreaterThanEqualAndStartedAtLessThan(
                        List.of(userId), c.getExerciseId(), from, to).stream()
                .map(s -> new ChallengeProgress.Point(s.getUserId(), VnTime.dateOf(s.getStartedAt()),
                        s.getCorrectReps()))
                .toList();
        ChallengeProgress.Result r = ChallengeProgress.of(ChallengeProgress.compute(
                c.getStartDate(), c.getEndDate(), c.getDailyTarget(), today, points), userId);
        return ChallengeProgress.isCompleted(r, c.getDays());
    }
}
