package cn.edu.qhucraft.auth;

import cn.edu.qhucraft.common.DomainException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/** Bounded per-IP windows; the short critical section never includes password work. */
@Component
public class LoginThrottle {
    private static final int MAX_ATTEMPTS = 10;
    private static final int MAX_BUCKETS = 20000;
    private static final Duration WINDOW = Duration.ofMinutes(1);
    private final Clock clock;
    private final Map<String, Bucket> buckets = new HashMap<>();

    public LoginThrottle(Clock clock) { this.clock = clock; }

    public synchronized void check(String remoteIp) {
        String key = remoteIp == null ? "unknown" : remoteIp;
        Instant now = clock.instant();
        Bucket bucket = buckets.get(key);
        if (bucket != null && !now.isBefore(bucket.expiresAt)) {
            buckets.remove(key);
            bucket = null;
        }
        if (bucket == null) {
            if (buckets.size() >= MAX_BUCKETS) {
                buckets.entrySet().removeIf(entry -> !now.isBefore(entry.getValue().expiresAt));
            }
            if (buckets.size() >= MAX_BUCKETS) throw tooMany();
            bucket = new Bucket(now.plus(WINDOW));
            buckets.put(key, bucket);
        }
        if (bucket.count >= MAX_ATTEMPTS) throw tooMany();
        bucket.count++;
    }

    private static DomainException tooMany() {
        return new DomainException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_REQUESTS", "登录尝试过于频繁，请稍后再试");
    }

    private static final class Bucket {
        final Instant expiresAt;
        int count;
        Bucket(Instant expiresAt) { this.expiresAt = expiresAt; }
    }
}
