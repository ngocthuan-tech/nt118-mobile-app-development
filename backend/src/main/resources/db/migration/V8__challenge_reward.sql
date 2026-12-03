ALTER TABLE challenge_members ADD COLUMN reward_xp INTEGER NOT NULL DEFAULT 0;
-- Credit existing completed memberships once when upgrading.
WITH eligible AS (
    SELECT m.id, c.days
    FROM challenge_members m JOIN challenges c ON c.id = m.challenge_id
    JOIN workout_sessions s ON s.user_id = m.user_id AND s.exercise_id = c.exercise_id
    WHERE (s.started_at AT TIME ZONE 'Asia/Ho_Chi_Minh')::date BETWEEN c.start_date AND c.end_date
    GROUP BY m.id, c.days, c.daily_target, (s.started_at AT TIME ZONE 'Asia/Ho_Chi_Minh')::date
    HAVING sum(s.correct_reps) >= c.daily_target
), credited AS (
    UPDATE challenge_members SET reward_xp = 100
    WHERE id IN (SELECT id FROM eligible GROUP BY id, days HAVING count(*) = days)
    RETURNING user_id, reward_xp
), bonuses AS (
    SELECT user_id, sum(reward_xp) AS xp,
           to_char(current_timestamp AT TIME ZONE 'Asia/Ho_Chi_Minh', 'IYYY-"W"IW') AS week
    FROM credited GROUP BY user_id
)
UPDATE users u SET total_xp = u.total_xp + b.xp,
    weekly_xp = CASE WHEN u.week_key = b.week THEN u.weekly_xp ELSE 0 END + b.xp,
    week_key = b.week
FROM bonuses b WHERE u.id = b.user_id;
