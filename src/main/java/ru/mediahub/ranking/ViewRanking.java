package ru.mediahub.ranking;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import ru.mediahub.content.ContentLookup;
import ru.mediahub.content.ContentRef;
import ru.mediahub.content.ContentType;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.LongStream;

@Service
public class ViewRanking {
    private static final int WINDOW_MINUTES = 60;

    private final StringRedisTemplate redis;
    private final ContentLookup content;
    private final Clock clock;

    ViewRanking(StringRedisTemplate redis, ContentLookup content, Clock clock) {
        this.redis = redis;
        this.content = content;
        this.clock = clock;
    }

    public void recordView(ContentRef ref) {
        // Просмотры каждой минуты хранятся в отдельном Sorted Set.
        String key = "views:" + currentMinute();
        redis.opsForZSet().incrementScore(key, ref.type() + ":" + ref.id(), 1);
        redis.expire(key, Duration.ofMinutes(WINDOW_MINUTES + 1));
    }

    public List<Entry> top() {
        long now = currentMinute();
        List<String> previous = LongStream.range(1, WINDOW_MINUTES)
                .mapToObj(offset -> "views:" + (now - offset))
                .toList();
        var scores = redis.opsForZSet().unionWithScores("views:" + now, previous);
        List<Entry> result = new ArrayList<>();
        // ZUNION суммирует просмотры каждого материала и возвращает их по возрастанию.
        for (var score : new ArrayList<>(scores).reversed()) {
            String[] parts = score.getValue().split(":", 2);
            ContentRef ref = new ContentRef(ContentType.valueOf(parts[0]), Long.parseLong(parts[1]));
            // Удалённые материалы остаются в Redis до истечения TTL, поэтому ограничиваем выдачу после проверки.
            if (content.exists(ref)) {
                result.add(new Entry(parts[0].toLowerCase(Locale.ROOT), ref.id(), score.getScore().longValue()));
                if (result.size() == 10) {
                    break;
                }
            }
        }
        return result;
    }

    private long currentMinute() {
        return Math.floorDiv(clock.instant().getEpochSecond(), 60);
    }

    public record Entry(String type, long id, long views) {
    }
}
