package com.aicoach.api.social;

import com.aicoach.api.common.VnTime;
import com.aicoach.api.progress.ProgressService;
import com.aicoach.api.session.WorkoutSessionRepository;
import com.aicoach.api.user.UserAccount;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
public class ChallengeRewardService {
    static final int COMPLETION_XP = 100;
    private final ChallengeMemberRepository members;
    private final ChallengeRepository challenges;
    private final WorkoutSessionRepository sessions;
    private final ProgressService progress;

    public ChallengeRewardService(ChallengeMemberRepository members, ChallengeRepository challenges,
                                  WorkoutSessionRepository sessions, ProgressService progress) {
        this.members = members;
        this.challenges = challenges;
        this.sessions = sessions;
        this.progress = progress;
    }

    // Called inside the workout transaction with the user row locked.
    public void afterWorkout(UserAccount user, String exerciseId, Instant startedAt) {
        for (ChallengeMember member : members.eligible(user.getId(), exerciseId, VnTime.dateOf(startedAt))) {
            awardIfComplete(user, member, challenges.getReferenceById(member.getChallengeId()));
        }
    }

    public void awardIfComplete(UserAccount user, ChallengeMember member, Challenge challenge) {
        if (member.getRewardXp() != 0) return;
        var points = sessions.findByUserIdInAndExerciseIdAndStartedAtGreaterThanEqualAndStartedAtLessThan(
                List.of(user.getId()), challenge.getExerciseId(), VnTime.startOf(challenge.getStartDate()),
                VnTime.startOf(challenge.getEndDate().plusDays(1))).stream()
                .map(s -> new ChallengeProgress.Point(user.getId(), VnTime.dateOf(s.getStartedAt()), s.getCorrectReps()))
                .toList();
        var results = ChallengeProgress.compute(challenge.getStartDate(), challenge.getEndDate(),
                challenge.getDailyTarget(), challenge.getEndDate(), points);
        if (ChallengeProgress.of(results, user.getId()).completedDays() == challenge.getDays()) {
            member.setRewardXp(COMPLETION_XP);
            progress.addBonusXp(user, COMPLETION_XP);
        }
    }
}
