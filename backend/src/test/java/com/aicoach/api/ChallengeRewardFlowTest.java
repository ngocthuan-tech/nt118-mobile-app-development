package com.aicoach.api;

import com.aicoach.api.common.VnTime;
import com.aicoach.api.social.Challenge;
import com.aicoach.api.social.ChallengeRepository;
import com.aicoach.api.social.ChallengeRewardService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Thưởng XP khi hoàn thành thử thách, trên PostgreSQL thật: đủ mọi ngày mới thưởng, chỉ thưởng 1 lần
 * (kể cả gửi lại / gửi đồng thời), sai bài không tính, mỗi thành viên xét riêng.
 * Thử thách luôn bắt đầu "hôm nay" nên test lùi ngày bắt đầu về 2 ngày trước để có đủ 3 ngày tập.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ChallengeRewardFlowTest {

    private static final long REWARD = ChallengeRewardService.REWARD_XP;

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper mapper;
    @Autowired
    ChallengeRepository challenges;

    private final LocalDate today = VnTime.today(Clock.systemUTC());

    private record Account(String token, String id) {
    }

    @Test
    void rewardsOnceWhenTheLastDayReachesTheTarget() throws Exception {
        Account a = account("An");
        String id = threeDayChallenge(a, "squat", 50);

        saveSession(a, "squat", 50, 2);
        saveSession(a, "squat", 55, 1);
        saveSession(a, "squat", 49, 0);                     // ngày cuối còn thiếu 1 lần
        assertEquals(2 * (50 + 55 + 49), totalXp(a));
        assertEquals(0, rewardNotices(a, id));

        saveSession(a, "squat", 1, 0);                      // vừa chạm ngưỡng → thưởng
        assertEquals(2 * (50 + 55 + 50) + REWARD, totalXp(a));
        assertEquals(1, rewardNotices(a, id));

        saveSession(a, "squat", 30, 0);                     // tập thêm sau khi đã đủ → không thưởng lần 2
        saveSession(a, "squat", 10, 1);
        assertEquals(2 * (50 + 55 + 50 + 30 + 10) + REWARD, totalXp(a));
        assertEquals(1, rewardNotices(a, id));

        // Bảng trong thử thách vẫn theo số lần đúng, không lẫn XP thưởng
        MvcResult res = mvc.perform(get("/api/v1/challenges/" + id).header("Authorization", a.token())).andReturn();
        assertEquals(3, data(res).path("myCompletedDays").asInt());
        assertEquals(195, data(res).path("members").get(0).path("totalReps").asInt());
    }

    @Test
    void manyRepsInOneDayOrAnotherExerciseDoNotComplete() throws Exception {
        Account a = account("An");
        String id = threeDayChallenge(a, "squat", 50);

        saveSession(a, "squat", 150, 0);                    // dồn cả 150 lần vào 1 ngày → mới xong 1 ngày
        saveSession(a, "pushup", 60, 2);                    // sai bài
        saveSession(a, "pushup", 60, 1);

        assertEquals(2 * (150 + 60 + 60), totalXp(a));
        assertEquals(0, rewardNotices(a, id));
    }

    @Test
    void eachMemberIsRewardedIndependently() throws Exception {
        Account a = account("An");
        Account b = account("Bình");
        JsonNode created = createChallenge(a, "squat", 50);
        String id = created.path("id").asText();
        mvc.perform(post("/api/v1/challenges/join").header("Authorization", b.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + created.path("inviteCode").asText() + "\"}"))
                .andExpect(status().isOk());
        backdate(id);

        for (int daysAgo = 2; daysAgo >= 0; daysAgo--) {
            saveSession(a, "squat", 50, daysAgo);
            if (daysAgo > 0) saveSession(b, "squat", 50, daysAgo);   // Bình bỏ ngày cuối
        }
        assertEquals(2 * 150 + REWARD, totalXp(a));
        assertEquals(2 * 100, totalXp(b));
        assertEquals(0, rewardNotices(b, id));

        saveSession(b, "squat", 50, 0);
        assertEquals(2 * 150 + REWARD, totalXp(b));
        assertEquals(2 * 150 + REWARD, totalXp(a));          // An không được cộng thêm khi Bình hoàn thành
        assertEquals(1, rewardNotices(a, id));
        assertEquals(1, rewardNotices(b, id));
    }

    @Test
    void concurrentSessionsRewardExactlyOnceAndLoseNoXp() throws Exception {
        Account a = account("An");
        String id = threeDayChallenge(a, "squat", 50);
        saveSession(a, "squat", 50, 2);
        saveSession(a, "squat", 50, 1);

        int parallel = 6;                                   // 6 buổi của ngày cuối gửi cùng lúc, buổi nào cũng đủ ngưỡng
        ExecutorService pool = Executors.newFixedThreadPool(parallel);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        for (int i = 0; i < parallel; i++) {
            results.add(pool.submit(() -> {
                start.await();
                return mvc.perform(post("/api/v1/sessions").header("Authorization", a.token())
                                .contentType(MediaType.APPLICATION_JSON).content(sessionJson("squat", 50, 0)))
                        .andReturn().getResponse().getStatus();
            }));
        }
        start.countDown();
        for (Future<Integer> f : results) assertEquals(201, f.get(30, TimeUnit.SECONDS));
        pool.shutdown();

        assertEquals(2 * 50 * (2 + parallel) + REWARD, totalXp(a));
        assertEquals(1, rewardNotices(a, id));
    }

    // ------------------------------------------------------------------ helpers

    private String threeDayChallenge(Account a, String exercise, int target) throws Exception {
        String id = createChallenge(a, exercise, target).path("id").asText();
        backdate(id);
        return id;
    }

    private JsonNode createChallenge(Account a, String exercise, int target) throws Exception {
        String body = """
                {"title":"Thử thách thưởng XP","exerciseId":"%s","dailyTarget":%d,"days":3,"privateGroup":false}"""
                .formatted(exercise, target);
        MvcResult res = mvc.perform(post("/api/v1/challenges").header("Authorization", a.token())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return data(res);
    }

    /** Lùi thử thách 3 ngày về [hôm kia, hôm nay] để hôm nay là ngày cuối. */
    private void backdate(String challengeId) {
        Challenge c = challenges.findById(challengeId).orElseThrow();
        c.setStartDate(today.minusDays(2));
        c.setEndDate(today);
        challenges.save(c);
    }

    private void saveSession(Account a, String exercise, int correct, int daysAgo) throws Exception {
        mvc.perform(post("/api/v1/sessions").header("Authorization", a.token())
                        .contentType(MediaType.APPLICATION_JSON).content(sessionJson(exercise, correct, daysAgo)))
                .andExpect(status().isCreated());
    }

    /** Buổi tập toàn lần đúng (XP = 2 × số lần), bắt đầu vào đầu ngày Việt Nam của `daysAgo` ngày trước. */
    private String sessionJson(String exercise, int correct, int daysAgo) {
        Instant startedAt = VnTime.startOf(today.minusDays(daysAgo));
        return """
                {"exerciseId":"%s","startedAt":"%s","durationSec":120,"targetReps":%d,"totalReps":%d,\
                "correctReps":%d,"formErrors":{}}""".formatted(exercise, startedAt, correct, correct, correct);
    }

    private long totalXp(Account a) throws Exception {
        MvcResult res = mvc.perform(get("/api/v1/users/me").header("Authorization", a.token()))
                .andExpect(status().isOk()).andReturn();
        return data(res).path("totalXp").asLong();
    }

    private int rewardNotices(Account a, String challengeId) throws Exception {
        MvcResult res = mvc.perform(get("/api/v1/notifications").param("type", "challenge")
                        .header("Authorization", a.token()))
                .andExpect(status().isOk()).andReturn();
        int n = 0;
        for (JsonNode item : data(res).path("items")) {
            if ("CHALLENGE_DONE".equals(item.path("type").asText())
                    && challengeId.equals(item.path("challengeId").asText())) n++;
        }
        return n;
    }

    private Account account(String name) throws Exception {
        String email = "reward-" + UUID.randomUUID().toString().substring(0, 8) + "@gmail.com";
        String body = """
                {"displayName":"%s","email":"%s","password":"abc12345"}""".formatted(name, email);
        MvcResult res = mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn();
        String token = "Bearer " + data(res).path("accessToken").asText();
        MvcResult me = mvc.perform(get("/api/v1/users/me").header("Authorization", token)).andReturn();
        return new Account(token, data(me).path("id").asText());
    }

    private JsonNode data(MvcResult res) throws Exception {
        return mapper.readTree(res.getResponse().getContentAsString()).path("data");
    }
}
