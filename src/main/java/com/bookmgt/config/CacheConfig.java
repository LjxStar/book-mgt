package com.bookmgt.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.RedisConnectionFailureException;

@Configuration
@Slf4j
public class CacheConfig implements CachingConfigurer {
    @Override
    public CacheErrorHandler errorHandler() {
        return new CacheErrorHandler() {
            @Override
            public void handleCacheGetError(RuntimeException exception, Cache cache, Object key) {
                handle(exception, cache);
            }

            @Override
            public void handleCachePutError(RuntimeException exception, Cache cache, Object key, Object value) {
                handle(exception, cache);
            }

            @Override
            public void handleCacheEvictError(RuntimeException exception, Cache cache, Object key) {
                handle(exception, cache);
            }

            @Override
            public void handleCacheClearError(RuntimeException exception, Cache cache) {
                handle(exception, cache);
            }

            private void handle(RuntimeException exception, Cache cache) {
                if (exception instanceof RedisConnectionFailureException || exception instanceof QueryTimeoutException) {
                    log.debug("缓存 {} 暂时不可用，分类数据由 MySQL 提供", cache.getName(), exception);
                    return;
                }
                throw exception;
            }
        };
    }
}
