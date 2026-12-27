-- CherryIM P0-2 消息生命周期四模式 + 策略底座
-- 注意分库执行：
--   cherryim_im_01（IM 数据源）：im_message 生命周期字段
--   cherryim_dev （主数据源）  ：im_policy / im_policy_key

ALTER TABLE `im_message`
  ADD COLUMN `lifecycle_mode` tinyint NOT NULL DEFAULT 0 COMMENT '生命周期模式 0普通 1双向删除 2阅后即焚 3退出即删',
  ADD COLUMN `burn_ttl_ms` bigint NULL DEFAULT NULL COMMENT '阅后即焚TTL毫秒',
  ADD COLUMN `read_at` datetime(3) NULL DEFAULT NULL COMMENT '接收端首次已读时间',
  ADD COLUMN `burn_at` datetime(3) NULL DEFAULT NULL COMMENT '到期焚毁时间',
  ADD COLUMN `delete_scope` tinyint NULL DEFAULT NULL COMMENT '删除范围 1双向 2仅本端',
  ADD COLUMN `cipher_deleted_at` datetime(3) NULL DEFAULT NULL COMMENT '密文销毁时间',
  ADD INDEX `idx_lifecycle_burn` (`lifecycle_mode`, `burn_at`);

CREATE TABLE IF NOT EXISTS `im_policy` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `policy_json` text NOT NULL COMMENT '策略JSON快照',
  `version` bigint NOT NULL DEFAULT 1 COMMENT '策略版本号',
  `signature` text NULL COMMENT 'ECDSA P-256 签名(Base64)',
  `pub_key_id` varchar(64) NULL DEFAULT 'default' COMMENT '验签公钥ID',
  `locked` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否锁定（客户端不可放宽）',
  `enabled` tinyint(1) NOT NULL DEFAULT 1,
  `tenant_id` bigint NOT NULL DEFAULT 1,
  `is_del` tinyint(1) NOT NULL DEFAULT 0,
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='隐私安全策略快照';

-- 策略签名私钥（开发环境自动生成；生产环境应通过配置 cherryim.policy.sign-key-pem 注入，不落库）
CREATE TABLE IF NOT EXISTS `im_policy_key` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `pem` text NOT NULL COMMENT 'EC P-256 私钥 PEM(Base64)',
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='策略签名密钥(仅开发环境)';
