-- MySQL dump 10.13  Distrib 8.4.10, for Linux (x86_64)
--
-- Host: localhost    Database: express-delivery
-- ------------------------------------------------------
-- Server version	8.4.10

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Current Database: `express-delivery`
--

CREATE DATABASE /*!32312 IF NOT EXISTS*/ `express-delivery` /*!40100 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci */ /*!80016 DEFAULT ENCRYPTION='N' */;

USE `express-delivery`;

--
-- Table structure for table `distribution_centers`
--

DROP TABLE IF EXISTS `distribution_centers`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `distribution_centers` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '配送中心ID',
  `name` varchar(100) NOT NULL COMMENT '配送中心名称',
  `code` varchar(32) DEFAULT NULL COMMENT '配送中心编码',
  `address` varchar(255) NOT NULL COMMENT '详细地址',
  `coord_x` double DEFAULT NULL COMMENT '模拟路网X坐标',
  `coord_y` double DEFAULT NULL COMMENT '模拟路网Y坐标',
  `max_capacity` int DEFAULT '1000' COMMENT '最大仓储容量(件)',
  `vehicle_count` int DEFAULT '5' COMMENT '可用配送车辆数',
  `default_vehicle_load` double DEFAULT '100' COMMENT '单车默认最大载重(kg)',
  `open_time` varchar(16) DEFAULT '08:00' COMMENT '营业开始时间',
  `close_time` varchar(16) DEFAULT '22:00' COMMENT '营业结束时间',
  `contact_phone` varchar(32) DEFAULT NULL COMMENT '负责人电话',
  `status` tinyint DEFAULT '1' COMMENT '状态(1-运营中,0-停用)',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='配送中心表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `distribution_centers`
--

LOCK TABLES `distribution_centers` WRITE;
/*!40000 ALTER TABLE `distribution_centers` DISABLE KEYS */;
INSERT INTO `distribution_centers` VALUES (1,'主城区中心配送仓','DC-01','高新区物流大道 1 号',0,0,2000,5,120,'07:00','22:00','028-88001001',1,'2026-12-05 20:33:24','2026-12-05 20:33:24'),(2,'东郊备用分拨中心','DC-02','经开区港务路 88 号',8,4,1200,3,100,'08:00','21:00','028-88001002',1,'2026-12-05 20:33:24','2026-12-05 20:33:24');
/*!40000 ALTER TABLE `distribution_centers` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `merchants`
--

DROP TABLE IF EXISTS `merchants`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `merchants` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '商家ID',
  `center_id` bigint DEFAULT NULL COMMENT '关联配送中心ID',
  `name` varchar(100) NOT NULL COMMENT '商家名称',
  `contact_name` varchar(64) DEFAULT NULL COMMENT '联系人姓名',
  `contact_phone` varchar(32) NOT NULL COMMENT '联系电话',
  `address` varchar(255) NOT NULL COMMENT '商家地址',
  `coord_x` double DEFAULT NULL COMMENT '模拟路网X坐标',
  `coord_y` double DEFAULT NULL COMMENT '模拟路网Y坐标',
  `priority_level` tinyint DEFAULT '1' COMMENT '商家优先级(1-普通,2-重点,3-VIP)',
  `business_hours` varchar(64) DEFAULT '08:00-21:00' COMMENT '营业时间段',
  `status` tinyint DEFAULT '1' COMMENT '状态(1-正常营业,0-休息/停用)',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_merchants_center_id` (`center_id`)
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='商家表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `merchants`
--

LOCK TABLES `merchants` WRITE;
/*!40000 ALTER TABLE `merchants` DISABLE KEYS */;
INSERT INTO `merchants` VALUES (1,1,'北区鲜果超市','张伟','13900010001','北区北大街 12 号',2,3,3,'07:30-21:00',1,'2026-12-05 20:33:24','2026-12-05 20:33:24'),(2,1,'南区康宁大药房','李敏','13900010002','南区和平路 45 号',3,-1,3,'08:00-22:00',1,'2026-12-05 20:33:24','2026-12-05 20:33:24'),(3,1,'东城百货便利站','王磊','13900010003','东城区建设路 89 号',6,2,2,'08:00-21:30',1,'2026-12-05 20:33:24','2026-12-05 20:33:24'),(4,1,'西城数码广场','赵雪','13900010004','西城区科技街 18 号',-3,2.5,2,'09:00-21:00',1,'2026-12-05 20:33:24','2026-12-05 20:33:24'),(5,1,'大学城生活驿站','陈晨','13900010005','学府路 101 号',4.5,5,1,'08:30-22:00',1,'2026-12-05 20:33:24','2026-12-05 20:33:24');
/*!40000 ALTER TABLE `merchants` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `products`
--

DROP TABLE IF EXISTS `products`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `products` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '商品ID',
  `merchant_id` bigint NOT NULL COMMENT '所属商家ID',
  `name` varchar(128) NOT NULL COMMENT '商品名称',
  `category` varchar(64) DEFAULT NULL COMMENT '商品分类',
  `price` decimal(10,2) DEFAULT '0.00' COMMENT '商品单价',
  `weight` double DEFAULT '0.5' COMMENT '单件重量(kg)',
  `volume` double DEFAULT '0.01' COMMENT '单件体积(m3)',
  `stock` int DEFAULT '0' COMMENT '库存数量',
  `priority_level` tinyint DEFAULT '1' COMMENT '默认配送优先级(1-普通,2-优先,3-加急)',
  `description` varchar(500) DEFAULT NULL COMMENT '商品描述',
  `status` tinyint DEFAULT '1' COMMENT '状态(1-上架,0-下架)',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_products_merchant_id` (`merchant_id`)
) ENGINE=InnoDB AUTO_INCREMENT=7 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='商品表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `products`
--

LOCK TABLES `products` WRITE;
/*!40000 ALTER TABLE `products` DISABLE KEYS */;
INSERT INTO `products` VALUES (1,1,'冷链车厘子礼盒','生鲜',168.00,2.5,0.015,80,3,'低温保鲜，需优先配送',1,'2026-12-05 20:33:24','2026-12-05 20:33:24'),(2,1,'有机蔬菜组合箱','生鲜',59.90,4,0.03,120,2,'当日采摘蔬菜箱',1,'2026-12-05 20:33:24','2026-12-05 20:33:24'),(3,2,'应急常备医药箱','医药',129.00,1.8,0.012,60,3,'急用医疗物资，高优先级',1,'2026-12-05 20:33:24','2026-12-05 20:33:24'),(4,3,'家庭日用洗护套装','日用',89.00,5.2,0.025,200,1,'常规日用百货',1,'2026-12-05 20:33:24','2026-12-05 20:33:24'),(5,4,'27英寸办公显示器','数码',1299.00,6.5,0.06,35,2,'易碎电子产品，防震包装',1,'2026-12-05 20:33:24','2026-12-05 20:33:24'),(6,5,'校园教材包裹箱','图书',75.00,8,0.028,150,1,'批量教材与文具',1,'2026-12-05 20:33:24','2026-12-05 20:33:24');
/*!40000 ALTER TABLE `products` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `users`
--

DROP TABLE IF EXISTS `users`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `users` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '用户ID',
  `username` varchar(64) NOT NULL COMMENT '用户名',
  `password` varchar(128) DEFAULT NULL COMMENT '密码',
  `phone` varchar(32) NOT NULL COMMENT '手机号',
  `role` varchar(32) DEFAULT 'CUSTOMER' COMMENT '角色(ADMIN/CUSTOMER/COURIER/MERCHANT)',
  `address` varchar(255) DEFAULT NULL COMMENT '默认收货地址',
  `coord_x` double DEFAULT NULL COMMENT '模拟路网X坐标',
  `coord_y` double DEFAULT NULL COMMENT '模拟路网Y坐标',
  `avatar` varchar(255) DEFAULT NULL COMMENT '头像',
  `signature` varchar(255) DEFAULT NULL COMMENT '个性签名',
  `status` tinyint DEFAULT '1' COMMENT '状态(1-正常,0-禁用)',
  `last_login_time` datetime DEFAULT NULL COMMENT '最后登录时间',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_users_username` (`username`)
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `users`
--

LOCK TABLES `users` WRITE;
/*!40000 ALTER TABLE `users` DISABLE KEYS */;
INSERT INTO `users` VALUES (1,'admin','123456','13800000001','ADMIN','市中心物流调度大厅',0,0,'','系统总调度管理员',1,'2026-12-05 20:33:53','2026-12-05 20:33:22','2026-12-05 20:33:53'),(2,'merchant_fresh','123456','13800000002','MERCHANT','北区生鲜优选仓',2,3,'','极速生鲜合作商家',1,NULL,'2026-12-05 20:33:22','2026-12-05 20:33:22'),(3,'merchant_med','123456','13800000003','MERCHANT','南区康宁医药站',3,-1,'','应急医药优先配送',1,NULL,'2026-12-05 20:33:22','2026-12-05 20:33:22'),(4,'courier_01','123456','13800000004','COURIER','中心仓库A区车队',0,0,'','1号专车配送员',1,NULL,'2026-12-05 20:33:22','2026-12-05 20:33:22'),(5,'courier_02','123456','13800000005','COURIER','中心仓库B区车队',0,0,'','2号专车配送员',1,NULL,'2026-12-05 20:33:22','2026-12-05 20:33:22');
/*!40000 ALTER TABLE `users` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Dumping routines for database 'express-delivery'
--
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-12-05 12:43:17
