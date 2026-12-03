-- 小规模快递配送路径规划系统 - 第一阶段基础表结构
CREATE DATABASE IF NOT EXISTS `express-delivery` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE `express-delivery`;

CREATE TABLE IF NOT EXISTS `users` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '用户ID',
    `username` VARCHAR(64) NOT NULL COMMENT '用户名',
    `password` VARCHAR(128) DEFAULT NULL COMMENT '密码',
    `phone` VARCHAR(32) NOT NULL COMMENT '手机号',
    `role` VARCHAR(32) DEFAULT 'CUSTOMER' COMMENT '角色(ADMIN/CUSTOMER/COURIER/MERCHANT)',
    `address` VARCHAR(255) DEFAULT NULL COMMENT '默认收货地址',
    `coord_x` DOUBLE DEFAULT NULL COMMENT '模拟路网X坐标',
    `coord_y` DOUBLE DEFAULT NULL COMMENT '模拟路网Y坐标',
    `avatar` VARCHAR(255) DEFAULT NULL COMMENT '头像',
    `signature` VARCHAR(255) DEFAULT NULL COMMENT '个性签名',
    `status` TINYINT DEFAULT 1 COMMENT '状态(1-正常,0-禁用)',
    `last_login_time` DATETIME DEFAULT NULL COMMENT '最后登录时间',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_users_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

CREATE TABLE IF NOT EXISTS `distribution_centers` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '配送中心ID',
    `name` VARCHAR(100) NOT NULL COMMENT '配送中心名称',
    `code` VARCHAR(32) DEFAULT NULL COMMENT '配送中心编码',
    `address` VARCHAR(255) NOT NULL COMMENT '详细地址',
    `coord_x` DOUBLE DEFAULT NULL COMMENT '模拟路网X坐标',
    `coord_y` DOUBLE DEFAULT NULL COMMENT '模拟路网Y坐标',
    `max_capacity` INT DEFAULT 1000 COMMENT '最大仓储容量(件)',
    `vehicle_count` INT DEFAULT 5 COMMENT '可用配送车辆数',
    `default_vehicle_load` DOUBLE DEFAULT 100.0 COMMENT '单车默认最大载重(kg)',
    `open_time` VARCHAR(16) DEFAULT '08:00' COMMENT '营业开始时间',
    `close_time` VARCHAR(16) DEFAULT '22:00' COMMENT '营业结束时间',
    `contact_phone` VARCHAR(32) DEFAULT NULL COMMENT '负责人电话',
    `status` TINYINT DEFAULT 1 COMMENT '状态(1-运营中,0-停用)',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='配送中心表';

CREATE TABLE IF NOT EXISTS `merchants` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '商家ID',
    `center_id` BIGINT DEFAULT NULL COMMENT '关联配送中心ID',
    `name` VARCHAR(100) NOT NULL COMMENT '商家名称',
    `contact_name` VARCHAR(64) DEFAULT NULL COMMENT '联系人姓名',
    `contact_phone` VARCHAR(32) NOT NULL COMMENT '联系电话',
    `address` VARCHAR(255) NOT NULL COMMENT '商家地址',
    `coord_x` DOUBLE DEFAULT NULL COMMENT '模拟路网X坐标',
    `coord_y` DOUBLE DEFAULT NULL COMMENT '模拟路网Y坐标',
    `priority_level` TINYINT DEFAULT 1 COMMENT '商家优先级(1-普通,2-重点,3-VIP)',
    `business_hours` VARCHAR(64) DEFAULT '08:00-21:00' COMMENT '营业时间段',
    `status` TINYINT DEFAULT 1 COMMENT '状态(1-正常营业,0-休息/停用)',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_merchants_center_id` (`center_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商家表';

CREATE TABLE IF NOT EXISTS `products` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '商品ID',
    `merchant_id` BIGINT NOT NULL COMMENT '所属商家ID',
    `name` VARCHAR(128) NOT NULL COMMENT '商品名称',
    `category` VARCHAR(64) DEFAULT NULL COMMENT '商品分类',
    `price` DECIMAL(10, 2) DEFAULT 0.00 COMMENT '商品单价',
    `weight` DOUBLE DEFAULT 0.5 COMMENT '单件重量(kg)',
    `volume` DOUBLE DEFAULT 0.01 COMMENT '单件体积(m3)',
    `stock` INT DEFAULT 0 COMMENT '库存数量',
    `priority_level` TINYINT DEFAULT 1 COMMENT '默认配送优先级(1-普通,2-优先,3-加急)',
    `description` VARCHAR(500) DEFAULT NULL COMMENT '商品描述',
    `status` TINYINT DEFAULT 1 COMMENT '状态(1-上架,0-下架)',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_products_merchant_id` (`merchant_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品表';
