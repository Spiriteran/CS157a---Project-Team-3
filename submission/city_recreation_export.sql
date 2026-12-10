-- Export of a fresh load of schema.sql, generated with mysqldump. Load into an empty database.
CREATE DATABASE IF NOT EXISTS city_recreation;
USE city_recreation;

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!40101 SET NAMES utf8 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;
DROP TABLE IF EXISTS `CITY`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `CITY` (
  `city_id` int NOT NULL AUTO_INCREMENT,
  `name` varchar(100) NOT NULL,
  `state` char(2) NOT NULL,
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  PRIMARY KEY (`city_id`)
) ENGINE=InnoDB AUTO_INCREMENT=11 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `CITY` WRITE;
/*!40000 ALTER TABLE `CITY` DISABLE KEYS */;
INSERT INTO `CITY` VALUES (1,'San Jose','CA',1),(2,'Santa Clara','CA',1),(3,'Sunnyvale','CA',1),(4,'Mountain View','CA',1),(5,'Palo Alto','CA',1),(6,'Cupertino','CA',1),(7,'Milpitas','CA',1),(8,'Fremont','CA',1),(9,'Los Gatos','CA',1),(10,'Campbell','CA',1);
/*!40000 ALTER TABLE `CITY` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `COMMENT`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `COMMENT` (
  `comment_id` int NOT NULL AUTO_INCREMENT,
  `event_id` int NOT NULL,
  `user_id` int NOT NULL,
  `body` text NOT NULL,
  `created_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`comment_id`),
  KEY `event_id` (`event_id`),
  KEY `user_id` (`user_id`),
  CONSTRAINT `comment_ibfk_1` FOREIGN KEY (`event_id`) REFERENCES `EVENT` (`event_id`),
  CONSTRAINT `comment_ibfk_2` FOREIGN KEY (`user_id`) REFERENCES `USER` (`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=11 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `COMMENT` WRITE;
/*!40000 ALTER TABLE `COMMENT` DISABLE KEYS */;
INSERT INTO `COMMENT` VALUES (1,1,1,'I will bring an extra ball!','2026-12-09 18:46:43'),(2,1,2,'Sounds good, see you there.','2026-12-09 18:46:43'),(3,2,3,'Are parents allowed to watch?','2026-12-09 18:46:43'),(4,2,5,'Yes, bleachers are open.','2026-12-09 18:46:43'),(5,5,6,'What time does the first bracket start?','2026-12-09 18:46:43'),(6,5,7,'We start promptly at 1pm.','2026-12-09 18:46:43'),(7,6,9,'Go Team A!','2026-12-09 18:46:43'),(8,6,10,'Should be a great match.','2026-12-09 18:46:43'),(9,1,4,'I might be 5 mins late.','2026-12-09 18:46:43'),(10,2,1,'Can anyone give me a ride?','2026-12-09 18:46:43');
/*!40000 ALTER TABLE `COMMENT` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `EVENT`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `EVENT` (
  `event_id` int NOT NULL AUTO_INCREMENT,
  `reservation_id` int NOT NULL,
  `title` varchar(150) NOT NULL,
  `description` text,
  `visibility` varchar(20) NOT NULL DEFAULT 'PUBLIC',
  PRIMARY KEY (`event_id`),
  UNIQUE KEY `reservation_id` (`reservation_id`),
  CONSTRAINT `event_ibfk_1` FOREIGN KEY (`reservation_id`) REFERENCES `RESERVATION` (`reservation_id`),
  CONSTRAINT `chk_event_visibility` CHECK ((`visibility` in (_latin1'PUBLIC',_latin1'PRIVATE')))
) ENGINE=InnoDB AUTO_INCREMENT=11 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `EVENT` WRITE;
/*!40000 ALTER TABLE `EVENT` DISABLE KEYS */;
INSERT INTO `EVENT` VALUES (1,1,'Morning 5v5 Basketball','Casual pickup game','PUBLIC'),(2,2,'Youth Soccer Scrimmage','Local U12 teams','PUBLIC'),(3,3,'Corporate Retreat','Private event','PRIVATE'),(4,4,'Dance Rehearsal','Preparing for the showcase','PRIVATE'),(5,5,'Pickleball Tournament','Round robin','PUBLIC'),(6,6,'Little League Match','Championship game','PUBLIC'),(7,7,'Cancelled Event 1','No longer happening','PUBLIC'),(8,8,'Cancelled Event 2','No longer happening','PUBLIC'),(9,9,'Cancelled Event 3','No longer happening','PUBLIC'),(10,10,'Cancelled Event 4','No longer happening','PUBLIC');
/*!40000 ALTER TABLE `EVENT` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `EVENT_PARTICIPANT`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `EVENT_PARTICIPANT` (
  `user_id` int NOT NULL,
  `event_id` int NOT NULL,
  `joined_time` datetime DEFAULT NULL,
  `status` varchar(30) NOT NULL DEFAULT 'GOING',
  PRIMARY KEY (`user_id`,`event_id`),
  KEY `event_id` (`event_id`),
  CONSTRAINT `event_participant_ibfk_1` FOREIGN KEY (`user_id`) REFERENCES `USER` (`user_id`),
  CONSTRAINT `event_participant_ibfk_2` FOREIGN KEY (`event_id`) REFERENCES `EVENT` (`event_id`),
  CONSTRAINT `chk_participant_status` CHECK ((`status` in (_latin1'GOING',_latin1'MAYBE',_latin1'DECLINED',_latin1'INVITED')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `EVENT_PARTICIPANT` WRITE;
/*!40000 ALTER TABLE `EVENT_PARTICIPANT` DISABLE KEYS */;
INSERT INTO `EVENT_PARTICIPANT` VALUES (1,1,NULL,'GOING'),(2,1,NULL,'GOING'),(3,2,NULL,'GOING'),(4,1,NULL,'MAYBE'),(5,2,NULL,'GOING'),(6,5,NULL,'GOING'),(7,5,NULL,'GOING'),(8,5,NULL,'DECLINED'),(9,6,NULL,'GOING'),(10,6,NULL,'GOING');
/*!40000 ALTER TABLE `EVENT_PARTICIPANT` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `FACILITY`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `FACILITY` (
  `facility_id` int NOT NULL AUTO_INCREMENT,
  `city_id` int NOT NULL,
  `name` varchar(150) NOT NULL,
  `address` varchar(255) DEFAULT NULL,
  `latitude` decimal(9,6) DEFAULT NULL,
  `longitude` decimal(9,6) DEFAULT NULL,
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  PRIMARY KEY (`facility_id`),
  KEY `city_id` (`city_id`),
  CONSTRAINT `facility_ibfk_1` FOREIGN KEY (`city_id`) REFERENCES `CITY` (`city_id`)
) ENGINE=InnoDB AUTO_INCREMENT=11 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `FACILITY` WRITE;
/*!40000 ALTER TABLE `FACILITY` DISABLE KEYS */;
INSERT INTO `FACILITY` VALUES (1,1,'Central Park Gym','100 Main St',37.336200,-121.885000,1),(2,1,'Southside Fields','200 South Ave',37.330200,-121.882000,1),(3,2,'Rivermark Courts','300 River Rd',37.340200,-121.875000,1),(4,3,'Sunnyvale Comm Center','400 Sun Way',37.350000,-121.910000,1),(5,4,'Shoreline Park','500 Shore Blvd',37.360000,-121.950000,1),(6,5,'Mitchell Park','600 Middlefield',37.320000,-121.850000,1),(7,6,'Memorial Park','700 Stevens Creek',37.338000,-121.880000,1),(8,7,'Milpitas Sports Center','800 E Calaveras',37.345000,-121.900000,1),(9,8,'Central Park Fremont','900 Paseo Padre',37.548300,-121.988600,1),(10,9,'Vasona Park','1000 Blossom Hill',37.325200,-121.886000,1);
/*!40000 ALTER TABLE `FACILITY` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `IMAGE`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `IMAGE` (
  `image_id` int NOT NULL AUTO_INCREMENT,
  `user_id` int NOT NULL,
  `event_id` int DEFAULT NULL,
  `comment_id` int DEFAULT NULL,
  `file_path` varchar(500) NOT NULL,
  `image_type` varchar(50) DEFAULT NULL,
  `img_size` int DEFAULT NULL,
  PRIMARY KEY (`image_id`),
  KEY `user_id` (`user_id`),
  KEY `event_id` (`event_id`),
  KEY `comment_id` (`comment_id`),
  CONSTRAINT `image_ibfk_1` FOREIGN KEY (`user_id`) REFERENCES `USER` (`user_id`),
  CONSTRAINT `image_ibfk_2` FOREIGN KEY (`event_id`) REFERENCES `EVENT` (`event_id`),
  CONSTRAINT `image_ibfk_3` FOREIGN KEY (`comment_id`) REFERENCES `COMMENT` (`comment_id`),
  CONSTRAINT `chk_image_association` CHECK ((((`event_id` is not null) and (`comment_id` is null)) or ((`event_id` is null) and (`comment_id` is not null))))
) ENGINE=InnoDB AUTO_INCREMENT=11 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `IMAGE` WRITE;
/*!40000 ALTER TABLE `IMAGE` DISABLE KEYS */;
INSERT INTO `IMAGE` VALUES (1,1,1,NULL,'/images/events/bball1.jpg','image/jpeg',1024),(2,2,1,NULL,'/images/events/bball2.jpg','image/jpeg',2048),(3,3,2,NULL,'/images/events/soccer1.jpg','image/jpeg',1500),(4,1,NULL,1,'/images/comments/ball.jpg','image/png',500),(5,5,2,NULL,'/images/events/field.jpg','image/jpeg',3000),(6,6,5,NULL,'/images/events/bracket.png','image/png',1200),(7,9,6,NULL,'/images/events/baseball.jpg','image/jpeg',1800),(8,4,NULL,9,'/images/comments/traffic.jpg','image/jpeg',800),(9,7,5,NULL,'/images/events/paddle.jpg','image/jpeg',900),(10,10,6,NULL,'/images/events/trophy.jpg','image/jpeg',2200);
/*!40000 ALTER TABLE `IMAGE` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `PREFERENCE`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `PREFERENCE` (
  `user_id` int NOT NULL,
  `default_city_id` int DEFAULT NULL,
  `default_sport` varchar(100) DEFAULT NULL,
  `map_radius` int NOT NULL DEFAULT '10',
  `notify_pref` varchar(30) NOT NULL DEFAULT 'EMAIL',
  `calendar_view` varchar(20) NOT NULL DEFAULT 'MONTH',
  PRIMARY KEY (`user_id`),
  KEY `default_city_id` (`default_city_id`),
  CONSTRAINT `preference_ibfk_1` FOREIGN KEY (`user_id`) REFERENCES `USER` (`user_id`),
  CONSTRAINT `preference_ibfk_2` FOREIGN KEY (`default_city_id`) REFERENCES `CITY` (`city_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `PREFERENCE` WRITE;
/*!40000 ALTER TABLE `PREFERENCE` DISABLE KEYS */;
INSERT INTO `PREFERENCE` VALUES (1,1,'Basketball',10,'EMAIL','MONTH'),(2,1,'Soccer',15,'SMS','WEEK'),(3,2,'Tennis',5,'NONE','DAY'),(4,1,'Swimming',20,'EMAIL','MONTH'),(5,3,'Volleyball',10,'NONE','WEEK'),(6,4,'Basketball',25,'EMAIL','MONTH'),(7,5,'Baseball',15,'SMS','WEEK'),(8,6,'Soccer',5,'EMAIL','DAY'),(9,7,'Tennis',10,'EMAIL','MONTH'),(10,8,'Badminton',20,'EMAIL','MONTH');
/*!40000 ALTER TABLE `PREFERENCE` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `RESERVATION`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `RESERVATION` (
  `reservation_id` int NOT NULL AUTO_INCREMENT,
  `user_id` int NOT NULL,
  `slot_id` int NOT NULL,
  `status` varchar(30) NOT NULL DEFAULT 'CONFIRMED',
  `active_slot_id` int GENERATED ALWAYS AS ((case when (`status` = _utf8mb4'CONFIRMED') then `slot_id` else NULL end)) STORED,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`reservation_id`),
  UNIQUE KEY `uk_active_slot` (`active_slot_id`),
  KEY `user_id` (`user_id`),
  KEY `slot_id` (`slot_id`),
  CONSTRAINT `reservation_ibfk_1` FOREIGN KEY (`user_id`) REFERENCES `USER` (`user_id`),
  CONSTRAINT `reservation_ibfk_2` FOREIGN KEY (`slot_id`) REFERENCES `TIME_SLOT` (`slot_id`),
  CONSTRAINT `chk_reservation_status` CHECK ((`status` in (_latin1'CONFIRMED',_latin1'CANCELLED')))
) ENGINE=InnoDB AUTO_INCREMENT=11 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `RESERVATION` WRITE;
/*!40000 ALTER TABLE `RESERVATION` DISABLE KEYS */;
INSERT INTO `RESERVATION` (`reservation_id`, `user_id`, `slot_id`, `status`, `created_at`) VALUES (1,3,1,'CONFIRMED','2026-12-09 18:46:43'),(2,7,3,'CONFIRMED','2026-12-09 18:46:43'),(3,8,4,'CANCELLED','2026-12-09 18:46:43'),(4,9,6,'CONFIRMED','2026-12-09 18:46:43'),(5,10,8,'CONFIRMED','2026-12-09 18:46:43'),(6,4,9,'CONFIRMED','2026-12-09 18:46:43'),(7,2,10,'CANCELLED','2026-12-09 18:46:43'),(8,1,2,'CANCELLED','2026-12-09 18:46:43'),(9,5,5,'CANCELLED','2026-12-09 18:46:43'),(10,6,7,'CANCELLED','2026-12-09 18:46:43');
/*!40000 ALTER TABLE `RESERVATION` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `ROLE`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `ROLE` (
  `role_id` int NOT NULL AUTO_INCREMENT,
  `role_name` varchar(50) NOT NULL,
  PRIMARY KEY (`role_id`),
  UNIQUE KEY `role_name` (`role_name`),
  CONSTRAINT `chk_role_name` CHECK ((`role_name` in (_latin1'GENERAL_USER',_latin1'RESERVATION_USER',_latin1'ADMIN')))
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `ROLE` WRITE;
/*!40000 ALTER TABLE `ROLE` DISABLE KEYS */;
INSERT INTO `ROLE` VALUES (3,'ADMIN'),(1,'GENERAL_USER'),(2,'RESERVATION_USER');
/*!40000 ALTER TABLE `ROLE` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `SLOT_LOCK`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `SLOT_LOCK` (
  `lock_id` int NOT NULL AUTO_INCREMENT,
  `user_id` int NOT NULL,
  `slot_id` int NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `expires_at` datetime NOT NULL,
  PRIMARY KEY (`lock_id`),
  UNIQUE KEY `slot_id` (`slot_id`),
  KEY `user_id` (`user_id`),
  CONSTRAINT `slot_lock_ibfk_1` FOREIGN KEY (`user_id`) REFERENCES `USER` (`user_id`),
  CONSTRAINT `slot_lock_ibfk_2` FOREIGN KEY (`slot_id`) REFERENCES `TIME_SLOT` (`slot_id`)
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `SLOT_LOCK` WRITE;
/*!40000 ALTER TABLE `SLOT_LOCK` DISABLE KEYS */;
INSERT INTO `SLOT_LOCK` VALUES (1,2,2,'2026-09-30 10:00:00','2026-09-30 10:15:00'),(2,3,5,'2026-09-30 10:10:00','2026-09-30 10:25:00'),(3,4,7,'2026-09-30 11:00:00','2026-09-30 11:15:00'),(4,7,10,'2026-09-30 11:00:00','2026-09-30 11:15:00');
/*!40000 ALTER TABLE `SLOT_LOCK` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `SPACE`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `SPACE` (
  `space_id` int NOT NULL AUTO_INCREMENT,
  `facility_id` int NOT NULL,
  `name` varchar(150) NOT NULL,
  `space_type` varchar(100) DEFAULT NULL,
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  `access_fee` decimal(10,2) NOT NULL DEFAULT '0.00',
  `is_reservable` tinyint(1) NOT NULL DEFAULT '0',
  `reservation_fee` decimal(10,2) NOT NULL DEFAULT '0.00',
  `description` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`space_id`),
  KEY `facility_id` (`facility_id`),
  CONSTRAINT `space_ibfk_1` FOREIGN KEY (`facility_id`) REFERENCES `FACILITY` (`facility_id`),
  CONSTRAINT `chk_space_access_fee` CHECK ((`access_fee` >= 0.00)),
  CONSTRAINT `chk_space_reservable_fee` CHECK (((`is_reservable` = true) or (`reservation_fee` = 0.00))),
  CONSTRAINT `chk_space_reservation_fee` CHECK ((`reservation_fee` >= 0.00))
) ENGINE=InnoDB AUTO_INCREMENT=13 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `SPACE` WRITE;
/*!40000 ALTER TABLE `SPACE` DISABLE KEYS */;
INSERT INTO `SPACE` VALUES (1,1,'Indoor Court A','Basketball Court',1,0.00,1,15.00,NULL),(2,1,'Indoor Court B','Basketball Court',1,5.00,1,15.00,NULL),(3,2,'Field 1','Soccer Field',1,0.00,1,25.00,NULL),(4,2,'Field 2','Soccer Field',1,0.00,0,0.00,NULL),(5,3,'Tennis Court 1','Tennis Court',1,0.00,1,10.00,NULL),(6,4,'Multi-purpose Room','Studio',1,20.00,1,0.00,NULL),(7,5,'Volleyball Sand 1','Volleyball Court',1,0.00,0,0.00,NULL),(8,6,'Pickleball 1','Pickleball Court',1,0.00,1,0.00,NULL),(9,7,'Baseball Diamond A','Baseball Field',1,0.00,1,30.00,NULL),(10,8,'Lap Pool Lane 1','Pool',1,5.00,0,0.00,NULL),(11,9,'Fremont Court 1','Basketball Court',1,0.00,1,12.00,NULL),(12,10,'Vasona Field 1','Soccer Field',1,0.00,0,0.00,NULL);
/*!40000 ALTER TABLE `SPACE` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `SYSTEM_LOG`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `SYSTEM_LOG` (
  `log_id` int NOT NULL AUTO_INCREMENT,
  `user_id` int DEFAULT NULL,
  `action` varchar(255) NOT NULL,
  `logged_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`log_id`),
  KEY `user_id` (`user_id`),
  CONSTRAINT `system_log_ibfk_1` FOREIGN KEY (`user_id`) REFERENCES `USER` (`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=11 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `SYSTEM_LOG` WRITE;
/*!40000 ALTER TABLE `SYSTEM_LOG` DISABLE KEYS */;
INSERT INTO `SYSTEM_LOG` VALUES (1,1,'USER_LOGIN','2026-12-09 18:46:43'),(2,2,'UPDATE_PROFILE','2026-12-09 18:46:43'),(3,3,'CREATE_RESERVATION','2026-12-09 18:46:43'),(4,4,'APPROVE_EVENT','2026-12-09 18:46:43'),(5,5,'CANCEL_RESERVATION','2026-12-09 18:46:43'),(6,6,'UPLOAD_IMAGE','2026-12-09 18:46:43'),(7,7,'POST_COMMENT','2026-12-09 18:46:43'),(8,8,'USER_LOGOUT','2026-12-09 18:46:43'),(9,NULL,'SYSTEM_BACKUP','2026-12-09 18:46:43'),(10,NULL,'CLEANUP_EXPIRED_LOCKS','2026-12-09 18:46:43');
/*!40000 ALTER TABLE `SYSTEM_LOG` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `TIME_SLOT`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `TIME_SLOT` (
  `slot_id` int NOT NULL AUTO_INCREMENT,
  `space_id` int NOT NULL,
  `start_time` datetime NOT NULL,
  `end_time` datetime NOT NULL,
  `status` varchar(30) NOT NULL DEFAULT 'AVAILABLE',
  PRIMARY KEY (`slot_id`),
  UNIQUE KEY `uk_space_time` (`space_id`,`start_time`,`end_time`),
  CONSTRAINT `time_slot_ibfk_1` FOREIGN KEY (`space_id`) REFERENCES `SPACE` (`space_id`),
  CONSTRAINT `chk_timeslot_status` CHECK ((`status` in (_latin1'AVAILABLE',_latin1'RESERVED',_latin1'OPEN_PLAY',_latin1'CLOSED'))),
  CONSTRAINT `chk_timeslot_time` CHECK ((`end_time` > `start_time`))
) ENGINE=InnoDB AUTO_INCREMENT=18 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `TIME_SLOT` WRITE;
/*!40000 ALTER TABLE `TIME_SLOT` DISABLE KEYS */;
INSERT INTO `TIME_SLOT` VALUES (1,1,'2026-12-16 09:00:00','2026-12-16 10:00:00','AVAILABLE'),(2,2,'2026-12-16 10:00:00','2026-12-16 11:00:00','AVAILABLE'),(3,3,'2026-12-16 11:00:00','2026-12-16 12:00:00','AVAILABLE'),(4,4,'2026-12-16 12:00:00','2026-12-16 13:00:00','AVAILABLE'),(5,5,'2026-12-16 14:00:00','2026-12-16 15:00:00','AVAILABLE'),(6,6,'2026-12-17 09:00:00','2026-12-17 10:00:00','AVAILABLE'),(7,7,'2026-12-17 10:00:00','2026-12-17 11:00:00','AVAILABLE'),(8,8,'2026-12-17 11:00:00','2026-12-17 12:00:00','AVAILABLE'),(9,9,'2026-12-17 13:00:00','2026-12-17 14:00:00','AVAILABLE'),(10,10,'2026-12-17 15:00:00','2026-12-17 16:00:00','AVAILABLE'),(11,1,'2026-12-07 10:00:00','2026-12-07 11:00:00','AVAILABLE'),(12,1,'2026-12-16 13:00:00','2026-12-16 14:00:00','CLOSED'),(13,1,'2026-12-17 14:00:00','2026-12-17 15:00:00','AVAILABLE'),(14,11,'2026-12-16 10:00:00','2026-12-16 11:00:00','AVAILABLE'),(15,11,'2026-12-17 10:00:00','2026-12-17 11:00:00','AVAILABLE'),(16,12,'2026-12-16 11:00:00','2026-12-16 12:00:00','OPEN_PLAY'),(17,12,'2026-12-17 11:00:00','2026-12-17 12:00:00','OPEN_PLAY');
/*!40000 ALTER TABLE `TIME_SLOT` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `USER`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `USER` (
  `user_id` int NOT NULL AUTO_INCREMENT,
  `role_id` int NOT NULL,
  `email` varchar(255) NOT NULL,
  `password_hash` varchar(255) NOT NULL,
  `phone_num` varchar(30) DEFAULT NULL,
  `email_verified` tinyint(1) NOT NULL DEFAULT '0',
  `twofa_enabled` tinyint(1) NOT NULL DEFAULT '0',
  `billing_address` varchar(255) DEFAULT NULL,
  `payment_method_stub` varchar(100) DEFAULT NULL,
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  PRIMARY KEY (`user_id`),
  UNIQUE KEY `email` (`email`),
  KEY `role_id` (`role_id`),
  CONSTRAINT `user_ibfk_1` FOREIGN KEY (`role_id`) REFERENCES `ROLE` (`role_id`)
) ENGINE=InnoDB AUTO_INCREMENT=11 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `USER` WRITE;
/*!40000 ALTER TABLE `USER` DISABLE KEYS */;
INSERT INTO `USER` VALUES (1,1,'user1@example.com','120000$VdLEoBNLHA4dTfqCELZmEQ==$b3IueQ6aUs5iBM12XTYAzNLY45pNzmFXkP4kc1fp/pA=','408-555-0101',1,1,NULL,NULL,1),(2,2,'user2@example.com','120000$MLd8Yn9c9O0kUGbtSmQPrw==$cQphYYWRlwIelL/WpZ+QcJa6yXzbTupg3OAwadZlU/A=','408-555-0102',1,1,'200 Market St, San Jose, CA 95113','VISA-4242',1),(3,2,'user3@example.com','120000$nAhsw+YlX+AlCf03a5o5sA==$w5GOElcoBRl2hbEQA9KdUSnVvfWeVXzGqWm47S0GHHs=','408-555-0103',1,0,NULL,NULL,1),(4,3,'admin1@example.com','120000$KC6zCaQM6KOizX/HOLR8vw==$OGB0UxiPjJf8YRzgmoT+Ew+RVpLhdSj346heLnqsLBc=','408-555-0104',1,1,'300 Admin Way, San Jose, CA 95112','MASTERCARD-5555',1),(5,1,'user4@example.com','120000$IL7AYg5bbXOmZDxexYNikw==$tXhrIHmkPI1AVkPLauVM7UJ1d8h0xAilvbv0tHZmsUA=','408-555-0105',0,0,NULL,NULL,1),(6,1,'user5@example.com','120000$XR81kpT84TaKD1f2Elrfpg==$edydX9RCiyVVJIP4d+dkh5SLO6Jjqu+dLEeIFitKctU=','408-555-0106',1,0,NULL,NULL,1),(7,2,'user6@example.com','120000$zx0SUvP8F0cYtKlqAH91fQ==$D8zGO9e/HGwZD/pHROaZq5niB7b6C4YCYL8n9RYvj28=','408-555-0107',1,1,NULL,NULL,1),(8,3,'mod1@example.com','120000$dOtmF8IuFLsiqMXKUiCH9A==$iFwxLMuUNt9WLGJH8v76tgSjeXOIZmU6r2ovVQ1w5fQ=','408-555-0108',1,1,NULL,NULL,1),(9,2,'manager1@example.com','120000$yJoCSsevUzV9k+YzsFhWmg==$m40gzmPC0tDnak2wNyQ1Fst5E4VzcxIfY0E6PiSlFBc=','408-555-0109',1,1,'400 Manager Rd, Santa Clara, CA 95050','AMEX-3782',1),(10,1,'organizer1@example.com','120000$8F3w+jUPdxiSkl1VQa1xYg==$2cPhkz5FJV9Em9z6Cac8VGwZiUO6AoqsG0Gb53ov83g=','408-555-0110',1,1,NULL,NULL,1);
/*!40000 ALTER TABLE `USER` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `USER_FAVORITE`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `USER_FAVORITE` (
  `user_id` int NOT NULL,
  `space_id` int NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`user_id`,`space_id`),
  KEY `space_id` (`space_id`),
  CONSTRAINT `user_favorite_ibfk_1` FOREIGN KEY (`user_id`) REFERENCES `USER` (`user_id`),
  CONSTRAINT `user_favorite_ibfk_2` FOREIGN KEY (`space_id`) REFERENCES `SPACE` (`space_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `USER_FAVORITE` WRITE;
/*!40000 ALTER TABLE `USER_FAVORITE` DISABLE KEYS */;
INSERT INTO `USER_FAVORITE` VALUES (1,1,'2026-12-09 18:46:43'),(1,2,'2026-12-09 18:46:43'),(2,3,'2026-12-09 18:46:43'),(3,5,'2026-12-09 18:46:43'),(4,1,'2026-12-09 18:46:43'),(5,7,'2026-12-09 18:46:43'),(6,8,'2026-12-09 18:46:43'),(7,9,'2026-12-09 18:46:43'),(8,10,'2026-12-09 18:46:43'),(9,4,'2026-12-09 18:46:43'),(10,6,'2026-12-09 18:46:43');
/*!40000 ALTER TABLE `USER_FAVORITE` ENABLE KEYS */;
UNLOCK TABLES;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

