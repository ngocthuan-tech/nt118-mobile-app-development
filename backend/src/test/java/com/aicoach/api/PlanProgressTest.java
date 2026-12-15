package com.aicoach.api;

import com.aicoach.api.common.VnTime;
import com.aicoach.api.home.PlanProgress;
import com.aicoach.api.plan.PlanService.PlanDayDto;
import com.aicoach.api.plan.PlanService.PlanItemDto;
import com.aicoach.api.session.WorkoutSession;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Buổi giáo án chỉ xong khi tập đủ mọi bài; bài đã tập trong buổi đang làm được trả về để app bỏ qua. */
class PlanProgressTest {
    /** Mọi test mặc định chạy SAU ngày áp dụng quy tắc "tập đủ trong cùng một ngày". */
    private static final LocalDate TODAY = PlanProgress.SAME_DAY_RULE_FROM.plusDays(8);
    /** 0h (giờ Việt Nam) của TODAY. */
    private static final Instant MIDNIGHT = VnTime.startOf(TODAY);

    @Test
    void vietnamMidnightClearsPartialProgressAndPreventsCrossDayCompletion() {
        var plan = List.of(day(1, "squat", "lunge", "bridge"));
        var squat = session("squat", 1, 10, 5);
        var lunge = session("lunge", 1, 10, 10);
        squat.setStartedAt(MIDNIGHT.minusSeconds(2));     // 23:59:58 hôm qua
        lunge.setStartedAt(MIDNIGHT.minusSeconds(1));     // 23:59:59 hôm qua
        var partial = List.of(squat, lunge);
        assertEquals(List.of("squat", "lunge"), PlanProgress.compute(plan, partial, TODAY.minusDays(1)).doneExerciseIds());
        assertEquals(List.of(), PlanProgress.compute(plan, partial, TODAY).doneExerciseIds());
        var bridge = session("bridge", 1, 10, 10);
        bridge.setStartedAt(MIDNIGHT);                    // 00:00:00 hôm nay
        var result = PlanProgress.compute(plan, List.of(bridge, squat, lunge), TODAY);
        assertEquals(0, result.sessionsDone());
        assertEquals(List.of("bridge"), result.doneExerciseIds());
    }

    @Test
    void newWeekKeepsFinishedSessionsOnly() {
        var saved = List.of(session("squat", 0, 10, 10), session("jumping_jack", 0, 10, 10),
                session("lunge", 1, 10, 10));
        var result = PlanProgress.compute(days, saved, TODAY.plusDays(6));
        assertEquals(1, result.sessionsDone());
        assertEquals(1, result.currentDayIndex());
        assertEquals(List.of(), result.doneExerciseIds());
    }

    /** 17:00 (giờ Việt Nam) của TODAY. */
    private static final Instant T = MIDNIGHT.plusSeconds(17 * 3600);

    private final List<PlanDayDto> days = List.of(
            day(0, "jumping_jack", "squat"),
            day(1, "jumping_jack", "lunge", "chair_dip", "plank"),
            day(2, "pushup", "toe_touch"));

    @Test
    void oneExerciseDoesNotFinishTheDay() {
        List<WorkoutSession> s = List.of(session("jumping_jack", 0, 90, 90));

        PlanProgress.Result r = PlanProgress.compute(days, s, TODAY);

        assertEquals(0, r.sessionsDone());
        assertEquals(Integer.valueOf(0), r.currentDayIndex());
        assertEquals(List.of("jumping_jack"), r.doneExerciseIds());
    }

    @Test
    void allExercisesFinishTheDayAndOpenTheNextOne() {
        List<WorkoutSession> s = List.of(
                session("jumping_jack", 0, 90, 80),
                session("squat", 0, 45, 40),
                session("lunge", 1, 30, 30));

        PlanProgress.Result r = PlanProgress.compute(days, s, TODAY);

        assertEquals(1, r.sessionsDone());
        assertEquals(Integer.valueOf(1), r.currentDayIndex());
        assertEquals(List.of("lunge"), r.doneExerciseIds());
    }

    @Test
    void exerciseUnderHalfTargetDoesNotCount() {
        List<WorkoutSession> s = List.of(
                session("jumping_jack", 0, 90, 20),
                session("squat", 0, 45, 45));

        PlanProgress.Result r = PlanProgress.compute(days, s, TODAY);

        assertEquals(0, r.sessionsDone());
        assertEquals(List.of("squat"), r.doneExerciseIds());
    }

    @Test
    void legacySessionsStillCountOnePerDate() {
        List<WorkoutSession> s = new ArrayList<>();
        s.add(session("squat", null, 45, 40));                              // hôm nay
        WorkoutSession older = session("pushup", null, 36, 30);
        older.setStartedAt(T.minusSeconds(3 * 86_400));                       // 3 ngày trước
        s.add(older);

        PlanProgress.Result r = PlanProgress.compute(days, s, TODAY);

        assertEquals(2, r.sessionsDone());
        assertEquals(Integer.valueOf(2), r.currentDayIndex());
    }

    @Test
    void finishedPlanHasNoCurrentDay() {
        List<WorkoutSession> s = List.of(
                session("jumping_jack", 0, 1, 1), session("squat", 0, 1, 1),
                session("jumping_jack", 1, 1, 1), session("lunge", 1, 1, 1),
                session("chair_dip", 1, 1, 1), session("plank", 1, 1, 1),
                session("pushup", 2, 1, 1), session("toe_touch", 2, 1, 1));

        PlanProgress.Result r = PlanProgress.compute(days, s, TODAY);

        assertEquals(3, r.sessionsDone());
        assertNull(r.currentDayIndex());
    }

    /** Đúng lỗi được báo: hôm qua tập dở 1 bài, hôm nay chưa tập gì → không bài nào được hiện "Đã tập". */
    @Test
    void exerciseDoneYesterdayIsNotShownAsDoneToday() {
        WorkoutSession squat = session("squat", 0, 45, 45);
        squat.setStartedAt(T.minusSeconds(86_400));

        PlanProgress.Result r = PlanProgress.compute(days, List.of(squat), TODAY);

        assertEquals(0, r.sessionsDone());
        assertEquals(List.of(), r.doneExerciseIds());
    }

    /**
     * Trước ngày đổi quy tắc, app cho tập dở hôm trước rồi tập tiếp hôm sau. Những buổi đã xong kiểu đó
     * phải GIỮ NGUYÊN — nếu không, người dùng cũ bị tụt tiến độ (và mất luôn các buổi phía sau).
     */
    @Test
    void daysFinishedAcrossDatesBeforeTheRuleStayFinished() {
        LocalDate before = PlanProgress.SAME_DAY_RULE_FROM.minusDays(10);
        WorkoutSession jj = session("jumping_jack", 0, 90, 90);
        WorkoutSession squat = session("squat", 0, 45, 45);
        jj.setStartedAt(VnTime.startOf(before).plusSeconds(3600));                  // ngày A
        squat.setStartedAt(VnTime.startOf(before.plusDays(1)).plusSeconds(3600));   // ngày A+1 (tập tiếp)
        List<WorkoutSession> s = List.of(jj, squat,
                session("jumping_jack", 1, 1, 1), session("lunge", 1, 1, 1),
                session("chair_dip", 1, 1, 1), session("plank", 1, 1, 1));           // buổi 2 tập đủ hôm nay

        PlanProgress.Result r = PlanProgress.compute(days, s, TODAY);

        assertEquals(2, r.sessionsDone());
        assertEquals(Integer.valueOf(2), r.currentDayIndex());
    }

    /** Bài tập dở TRƯỚC ngày đổi quy tắc không được ghép với bài tập SAU ngày đó để thành một buổi. */
    @Test
    void partialProgressBeforeTheRuleIsNotMixedWithLaterDays() {
        WorkoutSession jj = session("jumping_jack", 0, 90, 90);
        jj.setStartedAt(VnTime.startOf(PlanProgress.SAME_DAY_RULE_FROM.minusDays(1)).plusSeconds(3600));
        List<WorkoutSession> s = List.of(jj, session("squat", 0, 45, 45));           // squat tập hôm nay

        PlanProgress.Result r = PlanProgress.compute(days, s, TODAY);

        assertEquals(0, r.sessionsDone());
        assertEquals(List.of("squat"), r.doneExerciseIds());
    }

    private static PlanDayDto day(int index, String... exerciseIds) {
        List<PlanItemDto> items = new ArrayList<>();
        for (String id : exerciseIds) items.add(new PlanItemDto(id, id, id, "reps", 3, 10));
        return new PlanDayDto(index, items);
    }

    private static WorkoutSession session(String exerciseId, Integer planDay, int target, int correct) {
        WorkoutSession s = new WorkoutSession();
        s.setExerciseId(exerciseId);
        s.setPlanId("fat-burn-4w");
        s.setPlanDay(planDay);
        s.setStartedAt(T);
        s.setTargetReps(target);
        s.setTotalReps(target);
        s.setCorrectReps(correct);
        return s;
    }
}
