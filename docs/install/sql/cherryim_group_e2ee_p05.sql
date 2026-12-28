-- CherryIM P0.5 群聊 Sender Keys（IM 数据源：cherryim_im_01）
-- 服务端只权威维护群 epoch 与经单聊 E2EE 加密后的 sender key 分发包，不接触任何群消息明文或密钥。

CREATE TABLE IF NOT EXISTS `im_e2ee_group_epoch` (
  `id` bigint UNSIGNED NOT NULL AUTO_INCREMENT COMMENT 'id',
  `room_id` bigint NOT NULL COMMENT '群房间ID',
  `epoch` bigint NOT NULL DEFAULT 1 COMMENT '群密钥纪元；成员变更后原子递增',
  `member_hash` varchar(64) NOT NULL DEFAULT '' COMMENT '当前成员集合指纹；用于自动对账 epoch',
  `tenant_id` bigint NOT NULL DEFAULT 1,
  `is_del` tinyint(1) NOT NULL DEFAULT 0,
  `create_by` bigint NULL DEFAULT NULL,
  `update_by` bigint NULL DEFAULT NULL,
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE KEY `uk_e2ee_group_epoch_room` (`room_id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '群聊 E2EE epoch 权威表' ROW_FORMAT = Dynamic;

CREATE TABLE IF NOT EXISTS `im_e2ee_group_key_dist` (
  `id` bigint UNSIGNED NOT NULL AUTO_INCREMENT COMMENT 'id',
  `room_id` bigint NOT NULL COMMENT '群房间ID',
  `epoch` bigint NOT NULL COMMENT '分发包所属 epoch',
  `sender_uid` bigint NOT NULL COMMENT '发送者 uid',
  `sender_key_id` varchar(64) NOT NULL COMMENT 'Sender Key ID',
  `target_uid` bigint NOT NULL COMMENT '接收成员 uid',
  `envelope_json` text NOT NULL COMMENT '用单聊 X3DH+DoubleRatchet 加密后的 Sender Key 分发包',
  `tenant_id` bigint NOT NULL DEFAULT 1,
  `is_del` tinyint(1) NOT NULL DEFAULT 0,
  `create_by` bigint NULL DEFAULT NULL,
  `update_by` bigint NULL DEFAULT NULL,
  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE KEY `uk_group_dist` (`room_id`, `epoch`, `sender_uid`, `target_uid`) USING BTREE,
  INDEX `idx_group_dist_pull` (`target_uid`, `room_id`, `epoch`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '群聊 Sender Key 密文分发表' ROW_FORMAT = Dynamic;
