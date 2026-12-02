-- V2: proof-of-ownership codes for emails (by email) and mobile numbers (by SMS).
-- A row is created when a code is sent, marked verified when the right code is entered,
-- and marked consumed when the employee/account is actually saved.
CREATE TABLE contact_verifications (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  requested_by BIGINT       NOT NULL,
  channel      VARCHAR(10)  NOT NULL,      -- EMAIL or SMS
  target       VARCHAR(150) NOT NULL,      -- the email address or mobile number being verified
  code_hash    VARCHAR(100) NOT NULL,      -- BCrypt hash; the code itself is never stored
  expires_at   DATETIME     NOT NULL,
  attempts     INT          NOT NULL DEFAULT 0,
  verified     BOOLEAN      NOT NULL DEFAULT FALSE,
  verified_at  DATETIME     NULL,
  consumed     BOOLEAN      NOT NULL DEFAULT FALSE,
  last_sent_at DATETIME     NOT NULL,
  created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_contact_ver_user FOREIGN KEY (requested_by) REFERENCES users(id),
  INDEX idx_contact_ver_lookup (requested_by, channel, target),
  INDEX idx_contact_ver_target (channel, target, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
