package com.testlum.testing.framework.webhook;

import com.testlum.testing.framework.inbound.server.dto.InboundRequest;
import com.testlum.testing.framework.webhook.matcher.WebhookMatchStrategy;
import lombok.extern.slf4j.Slf4j;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Received webhooks that no <webhook> step has claimed yet, kept per endpoint in arrival order.
 * <p>
 * Webhooks are buffered because they often arrive before the step that waits for them starts.
 * A claimed webhook leaves the buffer. An unclaimed one stays until the scenario it arrived in finishes.
 */
@Slf4j
public class WebhookBuffer {

    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();
    private final int maxPerEndpoint;

    /**
     * Start times of the running scenarios
     */
    private final List<Long> runningScenarioStarts = new ArrayList<>();

    public WebhookBuffer(final int maxPerEndpoint) {
        this.maxPerEndpoint = Math.max(1, maxPerEndpoint);
    }

    public long scenarioStarted() {
        synchronized (runningScenarioStarts) {
            long start = System.nanoTime();
            runningScenarioStarts.add(start);
            return start;
        }
    }

    /**
     * Releases the unclaimed webhooks that no running scenario can claim anymore
     */
    public void scenarioFinished(final long scenarioStart) {
        synchronized (runningScenarioStarts) {
            runningScenarioStarts.remove(scenarioStart);
            OptionalLong oldestRunningStart = runningScenarioStarts.isEmpty()
                    ? OptionalLong.empty() : OptionalLong.of(runningScenarioStarts.get(0));
            buckets.values().forEach(bucket -> releaseReceivedBefore(bucket, oldestRunningStart));
        }
    }

    public BufferedWebhook add(final InboundRequest request, final WebhookEndpoint endpoint) {
        synchronized (runningScenarioStarts) {
            BufferedWebhook webhook = new BufferedWebhook(request, endpoint);
            if (runningScenarioStarts.isEmpty()) {
                webhook.releaseUnclaimed();
                log.warn("No scenario is running to claim the webhook, its sender gets {}: {}",
                        BufferedWebhook.NOT_CLAIMED_STATUS, request);
            } else {
                addToBucket(webhook, bucket(endpoint));
            }
            return webhook;
        }
    }

    private void addToBucket(final BufferedWebhook webhook, final Bucket bucket) {
        bucket.lock.lock();
        try {
            dropOldestWhileFull(bucket, webhook.getEndpoint());
            bucket.webhooks.addLast(webhook);
            bucket.arrived.signalAll();
        } finally {
            bucket.lock.unlock();
        }
    }

    private void dropOldestWhileFull(final Bucket bucket, final WebhookEndpoint endpoint) {
        while (bucket.webhooks.size() >= maxPerEndpoint) {
            BufferedWebhook dropped = bucket.webhooks.removeFirst();
            dropped.releaseUnclaimed();
            log.warn("Webhook buffer for {} is full ({}), dropping the oldest unclaimed webhook, "
                            + "its sender gets {}: {}",
                    endpoint, maxPerEndpoint, BufferedWebhook.NOT_CLAIMED_STATUS, dropped.getRequest());
        }
    }

    /**
     * Takes the oldest buffered webhook of the endpoint that matches, waiting up to timeout
     */
    public Optional<BufferedWebhook> claim(final WebhookEndpoint endpoint,
                                          final WebhookMatchStrategy matcher,
                                          final Duration timeout) {
        Bucket bucket = bucket(endpoint);
        long deadline = System.nanoTime() + Math.max(0L, timeout.toNanos());
        bucket.lock.lock();
        try {
            return awaitFirstMatching(bucket, matcher, deadline);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        } finally {
            bucket.lock.unlock();
        }
    }

    private Optional<BufferedWebhook> awaitFirstMatching(final Bucket bucket,
                                                         final WebhookMatchStrategy matcher,
                                                         final long deadline) throws InterruptedException {
        while (true) {
            Optional<BufferedWebhook> claimed = takeFirstMatching(bucket, matcher);
            if (claimed.isPresent()) {
                return claimed;
            }
            long remaining = deadline - System.nanoTime();
            if (remaining <= 0L) {
                return Optional.empty();
            }
            bucket.arrived.awaitNanos(remaining);
        }
    }

    /**
     * Number of unclaimed webhooks of the endpoint.
     */
    public int size(final WebhookEndpoint endpoint) {
        Bucket bucket = bucket(endpoint);
        bucket.lock.lock();
        try {
            return bucket.webhooks.size();
        } finally {
            bucket.lock.unlock();
        }
    }

    private Optional<BufferedWebhook> takeFirstMatching(final Bucket bucket, final WebhookMatchStrategy matcher) {
        Iterator<BufferedWebhook> iterator = bucket.webhooks.iterator();
        while (iterator.hasNext()) {
            BufferedWebhook webhook = iterator.next();
            if (matches(matcher, webhook)) {
                iterator.remove();
                return Optional.of(webhook);
            }
        }
        return Optional.empty();
    }

    private boolean matches(final WebhookMatchStrategy matcher, final BufferedWebhook webhook) {
        try {
            return matcher.matches(webhook.getRequest());
        } catch (RuntimeException e) {
            log.debug("Webhook matcher failed on {}: {}", webhook.getRequest(), e.getMessage());
            return false;
        }
    }

    /**
     * Webhooks are in arrival order, so releasing stops at the first one that is kept.
     */
    private void releaseReceivedBefore(final Bucket bucket, final OptionalLong oldestRunningStart) {
        bucket.lock.lock();
        try {
            BufferedWebhook oldest = bucket.webhooks.peekFirst();
            while (oldest != null && !receivedSince(oldest, oldestRunningStart)) {
                bucket.webhooks.removeFirst();
                releaseUnclaimed(oldest);
                oldest = bucket.webhooks.peekFirst();
            }
        } finally {
            bucket.lock.unlock();
        }
    }

    private static boolean receivedSince(final BufferedWebhook webhook, final OptionalLong start) {
        return start.isPresent() && webhook.getReceivedAtNanos() - start.getAsLong() >= 0;
    }

    private static void releaseUnclaimed(final BufferedWebhook webhook) {
        webhook.releaseUnclaimed();
        log.info("Scenario finished and nobody claimed the webhook, its sender gets {}: {}",
                BufferedWebhook.NOT_CLAIMED_STATUS, webhook.getRequest());
    }

    private Bucket bucket(final WebhookEndpoint endpoint) {
        return buckets.computeIfAbsent(endpoint.getRoutingKey(), k -> new Bucket());
    }

    private static final class Bucket {
        private final ReentrantLock lock = new ReentrantLock();
        private final Condition arrived = lock.newCondition();
        private final Deque<BufferedWebhook> webhooks = new ArrayDeque<>();
    }
}
