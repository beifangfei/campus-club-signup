USE campus_club;

INSERT INTO users (username, display_name, password_hash, role) VALUES
('organizer',  '演示负责人 A', '{{DEMO_HASH_1}}', 'ORGANIZER'),
('organizer2', '演示负责人 B', '{{DEMO_HASH_2}}', 'ORGANIZER'),
('student1',   '演示学生 A', '{{DEMO_HASH_3}}', 'STUDENT'),
('student2',   '演示学生 B', '{{DEMO_HASH_4}}', 'STUDENT'),
('student3',   '演示学生 C', '{{DEMO_HASH_5}}', 'STUDENT')
ON DUPLICATE KEY UPDATE id = users.id;

INSERT INTO clubs (name, organizer_id)
SELECT '校园摄影社', id FROM users WHERE username = 'organizer'
ON DUPLICATE KEY UPDATE id = clubs.id;

INSERT INTO clubs (name, organizer_id)
SELECT '校园阅读社', id FROM users WHERE username = 'organizer2'
ON DUPLICATE KEY UPDATE id = clubs.id;

SET @beijing_now = UTC_TIMESTAMP() + INTERVAL 8 HOUR;

INSERT INTO activities (club_id, title, location, description, capacity, signup_deadline, starts_at)
SELECT c.id, '摄影分享会', '学生活动中心 201', '三位社员分享校园风景拍摄经验。此活动预留一个演示名额。',
       1, @beijing_now + INTERVAL 7 DAY, @beijing_now + INTERVAL 8 DAY
FROM clubs c WHERE c.name = '校园摄影社'
  AND NOT EXISTS (SELECT 1 FROM activities a WHERE a.club_id = c.id AND a.title = '摄影分享会');

INSERT INTO activities (club_id, title, location, description, capacity, signup_deadline, starts_at)
SELECT c.id, '街拍作品交流', '学生活动中心 102', '签到演示活动，已预置一名正式报名学生。',
       12, @beijing_now - INTERVAL 2 HOUR, @beijing_now - INTERVAL 1 HOUR
FROM clubs c WHERE c.name = '校园摄影社'
  AND NOT EXISTS (SELECT 1 FROM activities a WHERE a.club_id = c.id AND a.title = '街拍作品交流');

INSERT INTO activities (club_id, title, location, description, capacity, signup_deadline, starts_at)
SELECT c.id, '周末阅读交流', '图书馆 305', '自带一本喜欢的书参加交流。',
       16, @beijing_now + INTERVAL 9 DAY, @beijing_now + INTERVAL 10 DAY
FROM clubs c WHERE c.name = '校园阅读社'
  AND NOT EXISTS (SELECT 1 FROM activities a WHERE a.club_id = c.id AND a.title = '周末阅读交流');

INSERT INTO registrations (activity_id, student_id, status, submitted_at)
SELECT a.id, u.id, 'CONFIRMED', a.signup_deadline - INTERVAL 1 HOUR
FROM activities a JOIN clubs c ON a.club_id = c.id
JOIN users u ON u.username = 'student3'
WHERE a.title = '街拍作品交流' AND c.name = '校园摄影社'
  AND NOT EXISTS (SELECT 1 FROM registrations r WHERE r.activity_id = a.id AND r.student_id = u.id);
