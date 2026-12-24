package ru.mediahub.ranking;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import ru.mediahub.content.ContentDeleted;
import ru.mediahub.content.ContentRef;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Для каждой минуты Redis хранит отдельный Sorted Set: участник — материал (тип:id),
 * а его балл — число просмотров за эту минуту. Для рейтинга за час суммируем просмотры
 * каждого материала за текущую и 59 предыдущих минут. Результат кешируем на 30 секунд.
 */
@Service
public class ViewRanking {
    private static final int WINDOW_MINUTES = 60;
    // При промахе скрипт атомарно объединяет 60 минутных наборов и сохраняет результат.
    // При попадании сразу читаем топ-10 из кеша.
    private static final RedisScript<List> TOP = RedisScript.of("""
            if redis.call('EXISTS', KEYS[1]) == 0 then
                redis.call('ZUNIONSTORE', KEYS[1], #KEYS - 1, unpack(KEYS, 2))
                redis.call('EXPIRE', KEYS[1], 30)
            end
            return redis.call('ZREVRANGE', KEYS[1], 0, 9, 'WITHSCORES')
            """, List.class);

    private static final RedisScript<Long> REMOVE = RedisScript.of("""
            for _, key in ipairs(KEYS) do
                redis.call('ZREM', key, ARGV[1])
            end
            return 1
            """, Long.class);

    private final StringRedisTemplate redis;
    private final Clock clock;

    ViewRanking(StringRedisTemplate redis, Clock clock) {
        this.redis = redis;
        this.clock = clock;
    }

    public void recordView(ContentRef ref) {
        String key = "views:" + currentMinute();
        redis.opsForZSet().incrementScore(key, member(ref), 1);
        redis.expire(key, Duration.ofMinutes(WINDOW_MINUTES + 1));
    }

    public List<Entry> top() {
        List<?> scores = redis.execute(TOP, rankingKeys());
        List<Entry> result = new ArrayList<>();
        for (int i = 0; i < scores.size(); i += 2) {
            String[] parts = ((String) scores.get(i)).split(":", 2);
            long views = Long.parseLong((String) scores.get(i + 1));
            result.add(new Entry(parts[0].toLowerCase(Locale.ROOT), Long.parseLong(parts[1]), views));
        }
        return result;
    }

    @TransactionalEventListener
    void onContentDeleted(ContentDeleted event) {
        redis.execute(REMOVE, rankingKeys(), member(event.content()));
    }

    private List<String> rankingKeys() {
        long now = currentMinute();
        List<String> keys = new ArrayList<>(WINDOW_MINUTES + 1);
        keys.add("ranking:views");
        for (int offset = 0; offset < WINDOW_MINUTES; offset++) {
            keys.add("views:" + (now - offset));
        }
        return keys;
    }

    private static String member(ContentRef ref) {
        return ref.type() + ":" + ref.id();
    }

    private long currentMinute() {
        return Math.floorDiv(clock.instant().getEpochSecond(), 60);
    }

    public record Entry(String type, long id, long views) {
    }
}
