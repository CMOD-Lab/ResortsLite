package com.demo.resortslite;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Configuration;
import org.springframework.session.data.redis.config.annotation.web.http.EnableRedisHttpSession;

/**
 * Externalizes HttpSession and the booking cache to Redis (Amazon ElastiCache on EKS).
 * Connection settings come from REDIS_HOST, REDIS_PORT and REDIS_PASSWORD (see application.properties).
 */
@Configuration
@EnableRedisHttpSession(maxInactiveIntervalInSeconds = 1800)
@EnableCaching
public class SessionConfig {
}
