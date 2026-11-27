-- 开发演示库（H2，MySQL 兼容模式）
-- 生产环境请使用 系统设计/sql/schema.sql（MySQL 8）

CREATE TABLE IF NOT EXISTS sys_user (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  username      VARCHAR(32)  NOT NULL,
  password_hash VARCHAR(100) NOT NULL,
  display_name  VARCHAR(32)  NOT NULL,
  role          VARCHAR(16)  NOT NULL,
  status        VARCHAR(16)  NOT NULL DEFAULT 'ENABLED',
  last_login_at TIMESTAMP    NULL,
  created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uk_user_username UNIQUE (username)
);

CREATE TABLE IF NOT EXISTS sys_dict_item (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  dict_type   VARCHAR(24)  NOT NULL,
  item_code   VARCHAR(32)  NOT NULL,
  item_label  VARCHAR(64)  NOT NULL,
  sort_no     INT          NOT NULL DEFAULT 0,
  extra_value VARCHAR(64)  NULL,
  enabled     TINYINT      NOT NULL DEFAULT 1,
  remark      VARCHAR(200) NULL,
  created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uk_dict_type_code UNIQUE (dict_type, item_code)
);

CREATE TABLE IF NOT EXISTS topic (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  code          VARCHAR(16)  NOT NULL,
  source        VARCHAR(16)  NOT NULL,
  owner_user_id BIGINT       NULL,
  title         VARCHAR(120) NOT NULL,
  platform      VARCHAR(16)  NOT NULL,
  category      VARCHAR(32)  NOT NULL,
  follower_tier VARCHAR(16)  NOT NULL,
  scene         VARCHAR(32)  NOT NULL,
  hook          VARCHAR(32)  NOT NULL,
  selling_point VARCHAR(200) NOT NULL,
  publish_date  DATE         NOT NULL,
  shoot_plan    VARCHAR(200) NULL,
  memo          VARCHAR(500) NULL,
  account_ref   VARCHAR(64)  NULL,
  collect_date  DATE         NULL,
  status        VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE',
  created_by    BIGINT       NOT NULL,
  created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  deleted       TINYINT      NOT NULL DEFAULT 0,
  CONSTRAINT uk_topic_code UNIQUE (code),
  CONSTRAINT fk_topic_owner FOREIGN KEY (owner_user_id) REFERENCES sys_user (id),
  CONSTRAINT fk_topic_creator FOREIGN KEY (created_by) REFERENCES sys_user (id),
  CONSTRAINT chk_topic_owner CHECK (
    (source = 'SELF' AND owner_user_id IS NOT NULL) OR
    (source = 'SAMPLE' AND owner_user_id IS NULL)
  )
);
CREATE INDEX IF NOT EXISTS idx_topic_filter ON topic (platform, category, follower_tier, status, deleted);
CREATE INDEX IF NOT EXISTS idx_topic_owner ON topic (owner_user_id, status, deleted);
CREATE INDEX IF NOT EXISTS idx_topic_source ON topic (source, status, deleted);
CREATE INDEX IF NOT EXISTS idx_topic_publish ON topic (publish_date);

CREATE TABLE IF NOT EXISTS engagement (
  id             BIGINT AUTO_INCREMENT PRIMARY KEY,
  topic_id       BIGINT    NOT NULL,
  day_offset     INT       NOT NULL DEFAULT 7,
  collected_on   DATE      NOT NULL,
  likes          INT       NULL,
  collects       INT       NULL,
  comments       INT       NULL,
  state          VARCHAR(16) NOT NULL,
  missing_fields VARCHAR(64) NOT NULL DEFAULT '',
  recorded_by    BIGINT    NOT NULL,
  created_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uk_engagement_topic_day UNIQUE (topic_id, day_offset),
  CONSTRAINT fk_engagement_topic FOREIGN KEY (topic_id) REFERENCES topic (id),
  CONSTRAINT fk_engagement_recorder FOREIGN KEY (recorded_by) REFERENCES sys_user (id),
  CONSTRAINT chk_engagement_state CHECK (
    (state = 'COMPLETE' AND likes IS NOT NULL AND collects IS NOT NULL AND comments IS NOT NULL) OR
    (state = 'PARTIAL' AND (likes IS NULL OR collects IS NULL OR comments IS NULL)
      AND NOT (likes IS NULL AND collects IS NULL AND comments IS NULL)) OR
    (state = 'UNAVAILABLE' AND likes IS NULL AND collects IS NULL AND comments IS NULL)
  )
);
CREATE INDEX IF NOT EXISTS idx_engagement_collected ON engagement (collected_on);

CREATE TABLE IF NOT EXISTS score_batch (
  id             BIGINT AUTO_INCREMENT PRIMARY KEY,
  scheme_code    VARCHAR(32) NOT NULL DEFAULT 'INTERACTION_PERCENTILE',
  scheme_version VARCHAR(16) NOT NULL DEFAULT 'v1.0',
  threshold_n    INT         NOT NULL DEFAULT 8,
  trigger_type   VARCHAR(16) NOT NULL,
  operator_id    BIGINT      NULL,
  note           VARCHAR(200) NULL,
  computed_at    TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_batch_operator FOREIGN KEY (operator_id) REFERENCES sys_user (id)
);
CREATE INDEX IF NOT EXISTS idx_batch_time ON score_batch (computed_at);

CREATE TABLE IF NOT EXISTS topic_score (
  id             BIGINT AUTO_INCREMENT PRIMARY KEY,
  batch_id       BIGINT      NOT NULL,
  topic_id       BIGINT      NOT NULL,
  group_key      VARCHAR(96) NOT NULL,
  group_desc     VARCHAR(128) NOT NULL,
  group_n        INT         NOT NULL,
  raw_e          BIGINT      NOT NULL,
  rank_r         DECIMAL(6,2) NULL,
  ei             INT         NULL,
  state          VARCHAR(16) NOT NULL,
  missing_fields VARCHAR(64) NOT NULL DEFAULT '',
  created_at     TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uk_score_batch_topic UNIQUE (batch_id, topic_id),
  CONSTRAINT fk_score_batch FOREIGN KEY (batch_id) REFERENCES score_batch (id),
  CONSTRAINT fk_score_topic FOREIGN KEY (topic_id) REFERENCES topic (id),
  CONSTRAINT chk_score_state CHECK (
    (state = 'RANKED' AND ei IS NOT NULL AND rank_r IS NOT NULL) OR
    (state = 'UNDETERMINED' AND ei IS NULL)
  )
);
CREATE INDEX IF NOT EXISTS idx_score_topic ON topic_score (topic_id, batch_id);
CREATE INDEX IF NOT EXISTS idx_score_group ON topic_score (batch_id, group_key);

CREATE TABLE IF NOT EXISTS retrieval_log (
  id              BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id         BIGINT    NOT NULL,
  mode            VARCHAR(20) NOT NULL,
  platform        VARCHAR(16) NULL,
  category        VARCHAR(32) NULL,
  scene           VARCHAR(32) NULL,
  hook            VARCHAR(32) NULL,
  selling_point   VARCHAR(200) NULL,
  keyword         VARCHAR(120) NULL,
  candidate_count INT       NOT NULL DEFAULT 0,
  result_count    INT       NOT NULL DEFAULT 0,
  took_ms         INT       NOT NULL DEFAULT 0,
  created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_retrieval_user FOREIGN KEY (user_id) REFERENCES sys_user (id)
);
CREATE INDEX IF NOT EXISTS idx_retrieval_user_time ON retrieval_log (user_id, created_at);

CREATE TABLE IF NOT EXISTS retrieval_hit (
  id             BIGINT AUTO_INCREMENT PRIMARY KEY,
  log_id         BIGINT      NOT NULL,
  topic_id       BIGINT      NOT NULL,
  rank_no        INT         NOT NULL,
  similarity     DECIMAL(6,4) NOT NULL,
  matched_fields VARCHAR(64) NOT NULL DEFAULT '',
  reason         VARCHAR(300) NOT NULL DEFAULT '',
  CONSTRAINT uk_hit_log_rank UNIQUE (log_id, rank_no),
  CONSTRAINT fk_hit_log FOREIGN KEY (log_id) REFERENCES retrieval_log (id),
  CONSTRAINT fk_hit_topic FOREIGN KEY (topic_id) REFERENCES topic (id)
);
CREATE INDEX IF NOT EXISTS idx_hit_log ON retrieval_hit (log_id);

CREATE TABLE IF NOT EXISTS hot_topic (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  title      VARCHAR(120) NOT NULL,
  platform   VARCHAR(16)  NULL,
  category   VARCHAR(32)  NULL,
  angle      VARCHAR(200) NULL,
  source_url VARCHAR(300) NULL,
  valid_from DATE         NULL,
  valid_to   DATE         NULL,
  status     VARCHAR(16)  NOT NULL DEFAULT 'ENABLED',
  updated_by BIGINT       NOT NULL,
  created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_hot_updater FOREIGN KEY (updated_by) REFERENCES sys_user (id)
);
CREATE INDEX IF NOT EXISTS idx_hot_status ON hot_topic (status, valid_to);

CREATE TABLE IF NOT EXISTS operation_log (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id     BIGINT       NULL,
  username    VARCHAR(32)  NULL,
  action      VARCHAR(48)  NOT NULL,
  target_type VARCHAR(32)  NULL,
  target_id   VARCHAR(48)  NULL,
  summary     VARCHAR(300) NULL,
  ip          VARCHAR(45)  NULL,
  created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_op_time ON operation_log (created_at);
CREATE INDEX IF NOT EXISTS idx_op_user ON operation_log (user_id, created_at);

CREATE TABLE IF NOT EXISTS agent_log (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id       BIGINT       NULL,
  username      VARCHAR(32)  NULL,
  scene         VARCHAR(24)  NOT NULL,
  source        VARCHAR(16)  NOT NULL,
  model         VARCHAR(64)  NULL,
  input_chars   INT          NULL,
  input_summary VARCHAR(300) NULL,
  output_json   VARCHAR(4000) NULL,
  took_ms       INT          NULL,
  success       TINYINT      NOT NULL DEFAULT 1,
  error_message VARCHAR(300) NULL,
  created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_agent_time ON agent_log (created_at);
