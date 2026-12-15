package com.aicoach.api.home;

import com.aicoach.api.common.VnTime;
import com.aicoach.api.plan.PlanService.PlanDayDto;
import com.aicoach.api.plan.PlanService.PlanItemDto;
import com.aicoach.api.session.WorkoutSession;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Tính tiến độ giáo án từ các bài đã lưu (thuần Java, không cần DB → unit test được).
 *
 * Quy tắc:
 *  - Mỗi bài lưu kèm planDay (ngày của giáo án). Một buổi giáo án XONG khi MỌI bài của buổi đó
 *    đều có ít nhất 1 lần tập đạt ≥ 50% mục tiêu TRONG CÙNG MỘT NGÀY (giờ Việt Nam).
 *  - Tập dở không cộng dồn sang hôm sau: qua 0h, buổi đang dở tính lại từ đầu và doneExerciseIds
 *    chỉ gồm các bài tập trong hôm nay — khớp với "phút hôm nay / kcal đã đốt" ở Trang chủ.
 *  - Các buổi đi theo thứ tự: buổi kế tiếp chỉ mở khi buổi trước đã xong.
 *  - Dữ liệu cũ (trước V5, planDay = null) giữ quy tắc cũ: mỗi ngày có tập theo giáo án = 1 buổi.
 *  - Dữ liệu trước {@link #SAME_DAY_RULE_FROM} giữ quy tắc cũ (cộng dồn nhiều ngày): tiến độ là số
 *    TÍNH RA từ lịch sử chứ không lưu trong DB, nên đổi quy tắc mà áp lên cả dữ liệu cũ thì buổi
 *    người dùng đã hoàn thành sẽ biến mất.
 */
public final class PlanProgress {

    /**
     * Ngày bắt đầu áp dụng quy tắc "tập đủ trong cùng một ngày" (= ngày sau hôm triển khai bản sửa).
     * Bài tập trước ngày này vẫn được cộng dồn như bản cũ.
     */
    public static final LocalDate SAME_DAY_RULE_FROM = LocalDate.of(2026, 12, 16);

    /** Kết quả: số buổi đã xong + các bài đã tập của buổi đang làm (để app bỏ qua, không bắt tập lại). */
    public record Result(int sessionsDone, Integer currentDayIndex, List<String> doneExerciseIds) {
    }

    private PlanProgress() {
    }

    /** Một bài được tính "đã tập" cho giáo án khi đạt ít nhất một nửa mục tiêu. */
    static boolean countsTowardPlan(WorkoutSession s) {
        return s.getTargetReps() <= 0 || s.getCorrectReps() * 2 >= s.getTargetReps();
    }

    public static Result compute(List<PlanDayDto> days, List<WorkoutSession> planSessions, LocalDate today) {
        Set<LocalDate> legacyDates = new HashSet<>();
        // planDay → ngày tập → các bài đạt trong ngày đó
        Map<Integer, Map<LocalDate, Set<String>>> doneByDate = new HashMap<>();
        // planDay → các bài đạt trước SAME_DAY_RULE_FROM (cộng dồn theo quy tắc cũ)
        Map<Integer, Set<String>> doneBeforeRule = new HashMap<>();
        for (WorkoutSession s : planSessions) {
            LocalDate date = VnTime.dateOf(s.getStartedAt());
            if (date.isAfter(today)) continue;
            if (s.getPlanDay() == null) {
                legacyDates.add(date);
            } else if (countsTowardPlan(s)) {
                doneByDate.computeIfAbsent(s.getPlanDay(), k -> new HashMap<>())
                        .computeIfAbsent(date, k -> new HashSet<>()).add(s.getExerciseId());
                if (date.isBefore(SAME_DAY_RULE_FROM)) {
                    doneBeforeRule.computeIfAbsent(s.getPlanDay(), k -> new HashSet<>()).add(s.getExerciseId());
                }
            }
        }

        int done = Math.min(legacyDates.size(), days.size());
        while (done < days.size() && isComplete(days.get(done), doneByDate, doneBeforeRule)) {
            done++;
        }

        if (done >= days.size()) {
            return new Result(done, null, List.of());
        }
        PlanDayDto current = days.get(done);
        Set<String> doneToday = doneByDate.getOrDefault(current.dayIndex(), Map.of()).getOrDefault(today, Set.of());
        List<String> ordered = new ArrayList<>();
        for (PlanItemDto item : current.items()) {
            if (doneToday.contains(item.exerciseId())) ordered.add(item.exerciseId());
        }
        return new Result(done, current.dayIndex(), ordered);
    }

    /** Buổi xong khi có MỘT ngày tập đủ mọi bài, hoặc đã tập đủ (cộng dồn) trước khi đổi quy tắc. */
    private static boolean isComplete(PlanDayDto day, Map<Integer, Map<LocalDate, Set<String>>> doneByDate,
                                      Map<Integer, Set<String>> doneBeforeRule) {
        if (day.items().isEmpty()) return false;
        if (coversAll(day, doneBeforeRule.getOrDefault(day.dayIndex(), Set.of()))) return true;
        return doneByDate.getOrDefault(day.dayIndex(), Map.of()).values().stream()
                .anyMatch(ids -> coversAll(day, ids));
    }

    private static boolean coversAll(PlanDayDto day, Set<String> doneIds) {
        return day.items().stream().allMatch(item -> doneIds.contains(item.exerciseId()));
    }
}
