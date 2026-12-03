-- TeamUp — Hackathon Teammate Matching
-- PostgreSQL Schema with Unique Constraints & Atomic Team Integrity

CREATE TABLE IF NOT EXISTS users (
    id              BIGSERIAL PRIMARY KEY,
    email           VARCHAR(150) NOT NULL UNIQUE,
    password_hash   VARCHAR(255) NOT NULL,
    full_name       VARCHAR(120) NOT NULL,
    role            VARCHAR(30)  NOT NULL DEFAULT 'PARTICIPANT',
    enabled         BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_user_role CHECK (role IN ('PARTICIPANT', 'CAPTAIN', 'ADMIN'))
);

CREATE TABLE IF NOT EXISTS events (
    id              BIGSERIAL PRIMARY KEY,
    title           VARCHAR(150) NOT NULL,
    description     TEXT,
    theme           VARCHAR(100),
    start_date      DATE         NOT NULL,
    end_date        DATE         NOT NULL,
    max_team_size   INT          NOT NULL DEFAULT 4,
    created_by      BIGINT       REFERENCES users(id) ON DELETE SET NULL,
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_event_team_size CHECK (max_team_size >= 2 AND max_team_size <= 10)
);

CREATE TABLE IF NOT EXISTS profiles (
    id                  BIGSERIAL PRIMARY KEY,
    user_id             BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    event_id            BIGINT       NOT NULL REFERENCES events(id) ON DELETE CASCADE,
    display_name        VARCHAR(120) NOT NULL,
    headline            VARCHAR(200),
    bio                 TEXT,
    skills              TEXT         NOT NULL DEFAULT '',
    desired_skills      TEXT         NOT NULL DEFAULT '',
    primary_role        VARCHAR(80)  NOT NULL DEFAULT 'Full Stack',
    availability_hours  INT          NOT NULL DEFAULT 24,
    availability_slots  VARCHAR(255) NOT NULL DEFAULT 'MORNING,AFTERNOON,EVENING',
    timezone            VARCHAR(60)  NOT NULL DEFAULT 'UTC+5:30',
    github_url          VARCHAR(255),
    avatar_color        VARCHAR(20)  NOT NULL DEFAULT '#6366f1',
    created_at          TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_profile_user_event UNIQUE (user_id, event_id)
);

CREATE TABLE IF NOT EXISTS swipes (
    id              BIGSERIAL PRIMARY KEY,
    event_id        BIGINT      NOT NULL REFERENCES events(id) ON DELETE CASCADE,
    swiper_id       BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    target_id       BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    direction       VARCHAR(10) NOT NULL,
    created_at      TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_swipe_direction CHECK (direction IN ('LIKE', 'PASS')),
    CONSTRAINT chk_swipe_not_self CHECK (swiper_id <> target_id),
    CONSTRAINT uq_swipe_event_pair UNIQUE (event_id, swiper_id, target_id)
);

-- Canonical ordering (user_a_id < user_b_id) + unique constraint guarantees
-- exactly ONE match row per mutual like pair inside an event.
CREATE TABLE IF NOT EXISTS matches (
    id              BIGSERIAL PRIMARY KEY,
    event_id        BIGINT    NOT NULL REFERENCES events(id) ON DELETE CASCADE,
    user_a_id       BIGINT    NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    user_b_id       BIGINT    NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_match_canonical_order CHECK (user_a_id < user_b_id),
    CONSTRAINT uq_match_event_pair UNIQUE (event_id, user_a_id, user_b_id)
);

CREATE TABLE IF NOT EXISTS messages (
    id              BIGSERIAL PRIMARY KEY,
    match_id        BIGINT    NOT NULL REFERENCES matches(id) ON DELETE CASCADE,
    sender_id       BIGINT    NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    content         TEXT      NOT NULL,
    sent_at         TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS teams (
    id              BIGSERIAL PRIMARY KEY,
    event_id        BIGINT       NOT NULL REFERENCES events(id) ON DELETE CASCADE,
    name            VARCHAR(120) NOT NULL,
    description     TEXT,
    captain_id      BIGINT       NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    max_size        INT          NOT NULL DEFAULT 4,
    version         BIGINT       NOT NULL DEFAULT 0,
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_team_event_name UNIQUE (event_id, name),
    CONSTRAINT chk_team_max_size CHECK (max_size >= 2 AND max_size <= 10)
);

CREATE TABLE IF NOT EXISTS team_members (
    id              BIGSERIAL PRIMARY KEY,
    team_id         BIGINT      NOT NULL REFERENCES teams(id) ON DELETE CASCADE,
    user_id         BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    event_id        BIGINT      NOT NULL REFERENCES events(id) ON DELETE CASCADE,
    role_in_team    VARCHAR(30) NOT NULL DEFAULT 'MEMBER',
    joined_at       TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_team_member UNIQUE (team_id, user_id),
    CONSTRAINT uq_event_single_team UNIQUE (event_id, user_id),
    CONSTRAINT chk_team_member_role CHECK (role_in_team IN ('CAPTAIN', 'MEMBER'))
);

CREATE TABLE IF NOT EXISTS invitations (
    id              BIGSERIAL PRIMARY KEY,
    team_id         BIGINT       NOT NULL REFERENCES teams(id) ON DELETE CASCADE,
    inviter_id      BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    invitee_id      BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status          VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    message         VARCHAR(300),
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    responded_at    TIMESTAMP,
    CONSTRAINT chk_invitation_status CHECK (status IN ('PENDING', 'ACCEPTED', 'DECLINED', 'CANCELLED'))
);

CREATE TABLE IF NOT EXISTS blocks (
    id              BIGSERIAL PRIMARY KEY,
    blocker_id      BIGINT    NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    blocked_id      BIGINT    NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_block_not_self CHECK (blocker_id <> blocked_id),
    CONSTRAINT uq_block_pair UNIQUE (blocker_id, blocked_id)
);

CREATE TABLE IF NOT EXISTS reports (
    id              BIGSERIAL PRIMARY KEY,
    reporter_id     BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    reported_id     BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    event_id        BIGINT       REFERENCES events(id) ON DELETE SET NULL,
    reason          VARCHAR(120) NOT NULL,
    details         TEXT,
    status          VARCHAR(20)  NOT NULL DEFAULT 'OPEN',
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_report_status CHECK (status IN ('OPEN', 'REVIEWED', 'RESOLVED'))
);

-- Performance indexes
CREATE INDEX IF NOT EXISTS idx_profiles_event ON profiles(event_id);
CREATE INDEX IF NOT EXISTS idx_swipes_event_swiper ON swipes(event_id, swiper_id);
CREATE INDEX IF NOT EXISTS idx_matches_event_users ON matches(event_id, user_a_id, user_b_id);
CREATE INDEX IF NOT EXISTS idx_messages_match_sent ON messages(match_id, sent_at);
CREATE INDEX IF NOT EXISTS idx_invitations_invitee_status ON invitations(invitee_id, status);
CREATE INDEX IF NOT EXISTS idx_team_members_team ON team_members(team_id);
