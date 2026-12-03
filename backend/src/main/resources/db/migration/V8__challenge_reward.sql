-- =====================================================================
-- V8: Thưởng XP khi hoàn thành thử thách.
-- Mỗi cặp (thử thách, thành viên) chỉ được thưởng 1 lần: dấu "đã thưởng" nằm ngay trên dòng thành viên
-- (bảng đã có UNIQUE (challenge_id, user_id)). Server chỉ cộng XP khi câu
--   UPDATE ... SET rewarded_at = ... WHERE rewarded_at IS NULL
-- đổi đúng 1 dòng, nên hai yêu cầu đồng thời hay gửi lại kết quả cũng không cộng trùng.
--  reward_xp    số XP đã thưởng (NULL = chưa hoàn thành / chưa thưởng) — lưu lại để sau này đổi mức thưởng
--               không làm sai lịch sử
--  rewarded_at  thời điểm thưởng
-- =====================================================================
ALTER TABLE challenge_members ADD COLUMN reward_xp INTEGER;
ALTER TABLE challenge_members ADD COLUMN rewarded_at TIMESTAMP(6) WITH TIME ZONE;
