package ru.mediahub.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;
import ru.mediahub.article.ArticleResponse;
import ru.mediahub.podcast.dto.PodcastResponse;
import ru.mediahub.video.VideoResponse;

import java.time.Duration;

@Configuration(proxyBeanMethods = false)
@EnableCaching
class CacheConfig {
    @Bean
    RedisCacheManager cacheManager(RedisConnectionFactory connectionFactory, ObjectMapper mapper) {
        return RedisCacheManager.builder(connectionFactory)
                .transactionAware()
                .withCacheConfiguration("articles", cache(mapper, ArticleResponse.class))
                .withCacheConfiguration("videos", cache(mapper, VideoResponse.class))
                .withCacheConfiguration("podcasts", cache(mapper, PodcastResponse.class))
                .build();
    }

    private RedisCacheConfiguration cache(ObjectMapper mapper, Class<?> type) {
        var serializer = new Jackson2JsonRedisSerializer<>(mapper, type);
        return RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(Duration.ofMinutes(5))
                .serializeValuesWith(SerializationPair.fromSerializer(serializer));
    }
}
