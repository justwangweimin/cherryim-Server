-- CherryIM P2：管理员双人复核审批（主库 cherryim_dev，与 im_policy 同库）
-- 策略更新类高危操作先落 PENDING，由第二管理员（不同 uid）批准后生效
USE cherryim_dev;

CREATE TABLE IF NOT EXISTS `im_admin_approval` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT PRIMARY KEY,
  `approval_no` varchar(64) NOT NULL COMMENT '审批单号',
  `op_type` varchar(32) NOT NULL COMMENT '操作类型：POLICY_UPDATE',
  `payload_json` mediumtext NOT NULL COMMENT '待生效载荷（policyJson）',
  `status` varchar(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/APPROVED/REJECTED',
  `submit_uid` bigint unsigned NOT NULL COMMENT '提交管理员 uid',
  `submit_note` varchar(255) DEFAULT NULL,
  `approve_uid` bigint unsigned DEFAULT NULL COMMENT '复核管理员 uid（必须不同于提交者）',
  `approve_note` varchar(255) DEFAULT NULL,
  `applied_version` bigint unsigned DEFAULT NULL COMMENT '批准后生成的策略版本',
  `tenant_id` bigint unsigned NOT NULL DEFAULT 1,
  `create_by` bigint unsigned DEFAULT NULL,
  `update_by` bigint unsigned DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `is_del` tinyint NOT NULL DEFAULT 0,
  UNIQUE KEY `uk_approval_no` (`approval_no`),
  KEY `idx_status` (`status`, `is_del`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='管理员双人复核审批';
