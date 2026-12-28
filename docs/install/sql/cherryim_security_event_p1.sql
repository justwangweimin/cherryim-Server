-- CherryIM P1 隐私保险箱 + 安全事件哈希链审计
-- 分库执行：cherryim_dev（主数据源，与 im_policy / im_policy_key 同库）

CREATE TABLE IF NOT EXISTS `im_security_event` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `event_id` varchar(64) NOT NULL COMMENT '客户端事件 UUID（幂等）',
  `uid` bigint NOT NULL COMMENT '事件主体 uid',
  `room_id` bigint NULL DEFAULT NULL COMMENT '关联会话（可空）',
  `event_type` varchar(64) NOT NULL COMMENT 'SCREENSHOT_DETECTED/SCREEN_RECORDING/VAULT_LOCKOUT/...',
  `severity` varchar(16) NOT NULL COMMENT 'CONFIRMED / SUSPECTED',
  `device_id` varchar(128) NULL DEFAULT NULL COMMENT '设备短号或标识',
  `client_ts` bigint NULL DEFAULT NULL COMMENT '客户端事件时间戳（毫秒）',
  `detail_json` text NULL COMMENT '非敏感明细（严禁消息正文）',
  `signature` text NULL COMMENT '客户端事件签名（可选，Base64）',
  `prev_hash` varchar(64) NOT NULL COMMENT '前一条事件哈希',
  `row_hash` varchar(64) NOT NULL COMMENT '本条事件哈希 SHA256(prev_hash||canonical)',
  `review_status` varchar(16) NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN / FALSE_POSITIVE / ACTIONED',
  `tenant_id` bigint NOT NULL DEFAULT 1,
  `is_del` tinyint(1) NOT NULL DEFAULT 0,
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_event_id` (`event_id`),
  KEY `idx_uid_room` (`uid`, `room_id`, `id`),
  KEY `idx_type_time` (`event_type`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='隐私安全事件只追加哈希链审计';
