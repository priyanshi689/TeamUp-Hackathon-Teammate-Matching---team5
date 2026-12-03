-- TeamUp — Demo Seed Data
-- Note: Default password for all seeded demo accounts is: Password123!
-- BCrypt hash for "Password123!" (cost 10) is generated/verified in DataInitializer as well,
-- and this SQL file can be run directly against PostgreSQL.

INSERT INTO users (id, email, password_hash, full_name, role, enabled) VALUES
(1, 'admin@teamup.dev',    '$2a$10$8.UnVuG9HHgffUDAlk8qfOuVGkqRzgVymGe07xd00DMxs.AQubh4a', 'Priyanshi (Admin)',   'ADMIN',       TRUE),
(2, 'akshita@teamup.dev',  '$2a$10$8.UnVuG9HHgffUDAlk8qfOuVGkqRzgVymGe07xd00DMxs.AQubh4a', 'Akshita Sharma',      'CAPTAIN',     TRUE),
(3, 'aditya@teamup.dev',   '$2a$10$8.UnVuG9HHgffUDAlk8qfOuVGkqRzgVymGe07xd00DMxs.AQubh4a', 'Aditya Verma',        'PARTICIPANT', TRUE),
(4, 'dev@teamup.dev',      '$2a$10$8.UnVuG9HHgffUDAlk8qfOuVGkqRzgVymGe07xd00DMxs.AQubh4a', 'Dev Patel',           'PARTICIPANT', TRUE),
(5, 'maya@teamup.dev',     '$2a$10$8.UnVuG9HHgffUDAlk8qfOuVGkqRzgVymGe07xd00DMxs.AQubh4a', 'Maya Lin',            'PARTICIPANT', TRUE),
(6, 'rohan@teamup.dev',    '$2a$10$8.UnVuG9HHgffUDAlk8qfOuVGkqRzgVymGe07xd00DMxs.AQubh4a', 'Rohan Kulkarni',      'PARTICIPANT', TRUE)
ON CONFLICT (email) DO NOTHING;

INSERT INTO events (id, title, description, theme, start_date, end_date, max_team_size, created_by) VALUES
(1, 'HackSprint 2026', '48-hour AI & Cloud Systems Hackathon', 'AI & Developer Tools', '2026-12-12', '2026-12-14', 4, 1),
(2, 'FinTech Forge',   'Build next-gen open banking & payment rails', 'FinTech & Security', '2027-01-16', '2027-01-18', 3, 1)
ON CONFLICT DO NOTHING;

INSERT INTO profiles (user_id, event_id, display_name, headline, bio, skills, desired_skills, primary_role, availability_hours, availability_slots, timezone, github_url, avatar_color) VALUES
(2, 1, 'Akshita Sharma', 'Backend & Distributed Systems', 'Spring Boot, PostgreSQL, and WebSocket architect looking for frontend + ML teammates.', 'Java,Spring Boot,PostgreSQL,REST API,Docker', 'React,TypeScript,UI/UX,Python,ML', 'Backend', 36, 'MORNING,AFTERNOON,EVENING,NIGHT', 'UTC+5:30', 'https://github.com/akshita-dev', '#6366f1'),
(3, 1, 'Aditya Verma',   'Frontend & Product Design',     'Craft fast accessible UIs with React, Tailwind, and Figma prototypes.', 'React,TypeScript,CSS,Figma,UI/UX', 'Java,Spring Boot,PostgreSQL,Docker', 'Frontend', 32, 'MORNING,AFTERNOON,EVENING', 'UTC+5:30', 'https://github.com/aditya-ui', '#ec4899'),
(4, 1, 'Dev Patel',      'AI/ML & Data Engineer',         'LLM pipelines, embeddings, and Python FastAPI microservices.', 'Python,ML,PyTorch,PostgreSQL,FastAPI', 'React,Java,Spring Boot,UI/UX', 'AI/ML', 30, 'AFTERNOON,EVENING,NIGHT', 'UTC+5:30', 'https://github.com/dev-ml', '#10b981'),
(5, 1, 'Maya Lin',       'Full Stack & DevOps',           'Kubernetes, CI/CD, Node.js, and real-time collaborative apps.', 'TypeScript,Node.js,Docker,React,PostgreSQL', 'ML,UI/UX,Java', 'Full Stack', 28, 'MORNING,AFTERNOON,EVENING', 'UTC+8:00', 'https://github.com/mayalin', '#f59e0b'),
(6, 1, 'Rohan Kulkarni', 'Security & Systems',            'Auth, JWT, threat modeling, and Spring Security specialist.', 'Java,Spring Security,JWT,PostgreSQL,Linux', 'React,Figma,ML', 'Backend', 24, 'EVENING,NIGHT', 'UTC+5:30', 'https://github.com/rohan-sec', '#0ea5e9')
ON CONFLICT (user_id, event_id) DO NOTHING;

INSERT INTO teams (id, event_id, name, description, captain_id, max_size, version) VALUES
(1, 1, 'ByteBuilders', 'Building an AI-powered developer onboarding copilot', 2, 4, 0)
ON CONFLICT (event_id, name) DO NOTHING;

INSERT INTO team_members (team_id, user_id, event_id, role_in_team) VALUES
(1, 2, 1, 'CAPTAIN')
ON CONFLICT (team_id, user_id) DO NOTHING;

-- Sync sequences after explicit ID inserts
SELECT setval('users_id_seq',  COALESCE((SELECT MAX(id) FROM users), 1));
SELECT setval('events_id_seq', COALESCE((SELECT MAX(id) FROM events), 1));
SELECT setval('teams_id_seq',  COALESCE((SELECT MAX(id) FROM teams), 1));
