-- CherryIM P0 单聊 E2EE 增量脚本（存量库执行）
ALTER TABLE `im_message` MODIFY COLUMN `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '消息内容（E2EE 密文信封）';

CREATE TABLE IF NOT EXISTS `im_e2ee_prekey` (
  `id` bigint UNSIGNED NOT NULL AUTO_INCREMENT COMMENT 'id',
  `uid` bigint NOT NULL COMMENT '用户 uid',
  `identity_key` varchar(128) NOT NULL COMMENT 'X25519 身份公钥（Base64）',
  `signing_key` varchar(128) NOT NULL COMMENT 'Ed25519 签名公钥（Base64）',
  `signed_prekey_id` bigint NOT NULL COMMENT 'Signed PreKey ID',
  `signed_prekey_pub` varchar(128) NOT NULL COMMENT 'Signed PreKey 公钥（Base64）',
  `signed_prekey_sig` varchar(256) NOT NULL COMMENT 'Signed PreKey 签名（Base64）',
  `one_time_prekey_id` bigint NOT NULL COMMENT '一次性预密钥 ID',
  `one_time_prekey_pub` varchar(128) NOT NULL COMMENT '一次性预密钥公钥（Base64）',
  `reserved_until` datetime(3) NULL DEFAULT NULL COMMENT '预留过期时间（防并发复用）',
  `consumed` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否已消耗',
  `tenant_id` bigint NOT NULL DEFAULT 1,
  `is_del` tinyint(1) NOT NULL DEFAULT 0,
  `create_by` bigint NULL DEFAULT NULL,
  `update_by` bigint NULL DEFAULT NULL,
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE KEY `uk_uid_opk` (`uid`, `one_time_prekey_id`) USING BTREE,
  INDEX `idx_uid_unconsumed` (`uid`, `consumed`, `is_del`, `reserved_until`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = 'E2EE 预密钥中转表（仅公钥）' ROW_FORMAT = Dynamic;
