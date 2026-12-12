CREATE TABLE users (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    username varchar(32) NOT NULL UNIQUE,
    password_hash varchar(100) NOT NULL
);

CREATE TABLE drill_attempts (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    topic_id text NOT NULL,
    variant varchar(12) NOT NULL,
    result varchar(16) NOT NULL,
    hinted boolean NOT NULL DEFAULT false,
    explanation text,
    completed_status varchar(16),
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX drill_attempts_user_topic ON drill_attempts (user_id, topic_id, id);

CREATE TABLE user_topic_progress (
    user_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    topic_id text NOT NULL,
    status varchar(16) NOT NULL,
    hint_pending boolean NOT NULL DEFAULT false,
    PRIMARY KEY (user_id, topic_id)
);

CREATE TABLE review_queue_items (
    user_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    topic_id text NOT NULL,
    due_at timestamptz NOT NULL,
    PRIMARY KEY (user_id, topic_id)
);

CREATE TABLE user_notes (
    user_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    topic_id text NOT NULL,
    note varchar(280) NOT NULL,
    PRIMARY KEY (user_id, topic_id)
);
