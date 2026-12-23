package com.testlum.testing.framework.webhook;

import com.testlum.testing.framework.constant.ExceptionMessage;
import com.testlum.testing.framework.exception.DefaultFrameworkException;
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
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Received webhooks that no <webhook> step has claimed yet, kept per endpoint in arrival order.
 * <p>
 * Webhooks are buffered because they often arrive before the step that waits for them starts.
 * A claimed webhook leaves the buffer. An unclaimed one stays until the scenario it arrived in finishes.
 * Webhooks already answered by a <mock> are buffered too, so that a <webhook> step can verify them.
 */
@Slf4j
public class WebhookBuffer {

    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();
    private final int maxPerEndpoint;
    private final Object scenarioLock = new Object();
    /**
     * Start times of the running scenarios
     */
    private final List<Long> runningScenarioStarts = new ArrayList<>();

    public WebhookBuffer(final int maxPerEndpoint) {
        this.maxPerEndpoint = Math.max(1, maxPerEndpoint);
    }

    public ScenarioScope scenarioStarted() {
        synchronized (scenarioLock) {
            long start = System.nanoTime();
            runningScenarioStarts.add(start);
            return new ScenarioScope(start);
        }
    }

    public BufferedWebhook add(final InboundRequest request, final WebhookEndpoint endpoint) {
        return add(new BufferedWebhook(request, endpoint));
    }

    public BufferedWebhook add(final BufferedWebhook webhook) {
        synchronized (scenarioLock) {
            if (!runningScenarioStarts.isEmpty()) {
                bucket(webhook.getEndpoint()).add(webhook, maxPerEndpoint);
            } else if (webhook.releaseUnclaimed()) {
                log.warn("No scenario is running to claim the webhook, its sender gets {}: {}",
                        BufferedWebhook.NOT_CLAIMED_STATUS, webhook.getRequest());
            }
            return webhook;
        }
    }

    /**
     * Takes the oldest buffered webhook of the endpoint that matches, waiting up to timeout
     */
    public Optional<BufferedWebhook> claim(final WebhookEndpoint endpoint,
                                           final WebhookMatchStrategy matcher,
                                           final Duration timeout) {
        long deadline = System.nanoTime() + Math.max(0L, timeout.toNanos());
        try {
            return bucket(endpoint).claim(matcher, deadline);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new DefaultFrameworkException(String.format(ExceptionMessage.WEBHOOK_WAIT_INTERRUPTED, endpoint), e);
        }
    }

    /**
     * Number of unclaimed webhooks of the endpoint.
     */
    public int size(final WebhookEndpoint endpoint) {
        Bucket bucket = buckets.get(endpoint.getRoutingKey());
        return bucket == null ? 0 : bucket.size();
    }

    /**
     * Releases the unclaimed webhooks that no running scenario can claim anymore
     */
    private void scenarioFinished(final long scenarioStart) {
        synchronized (scenarioLock) {
            runningScenarioStarts.remove(scenarioStart);
            OptionalLong oldestRunningStart = runningScenarioStarts.isEmpty()
                    ? OptionalLong.empty() : OptionalLong.of(runningScenarioStarts.get(0));
            buckets.values().forEach(bucket -> bucket.releaseReceivedBefore(oldestRunningStart));
        }
    }

    private Bucket bucket(final WebhookEndpoint endpoint) {
        return buckets.computeIfAbsent(endpoint.getRoutingKey(), k -> new Bucket());
    }

    public final class ScenarioScope implements AutoCloseable {

        private final long start;
        private final AtomicBoolean closed = new AtomicBoolean();

        private ScenarioScope(final long start) {
            this.start = start;
        }

        @Override
        public void close() {
            if (closed.compareAndSet(false, true)) {
                scenarioFinished(start);
            }
        }
    }

    private static final class Bucket {
        private final ReentrantLock lock = new ReentrantLock();
        private final Condition arrived = lock.newCondition();
        private final Deque<BufferedWebhook> webhooks = new ArrayDeque<>();

        void add(final BufferedWebhook webhook, final int capacity) {
            lock.lock();
            try {
                dropOldestWhileFull(webhook.getEndpoint(), capacity);
                webhooks.addLast(webhook);
                arrived.signalAll();
            } finally {
                lock.unlock();
            }
        }

        private void dropOldestWhileFull(final WebhookEndpoint endpoint, final int capacity) {
            while (webhooks.size() >= capacity) {
                BufferedWebhook dropped = webhooks.removeFirst();
                if (dropped.releaseUnclaimed()) {
                    log.warn("Webhook buffer for {} is full ({}), dropping the oldest unclaimed webhook, "
                                    + "its sender gets {}: {}",
                            endpoint, capacity, BufferedWebhook.NOT_CLAIMED_STATUS, dropped.getRequest());
                } else {
                    log.warn("Webhook buffer for {} is full ({}), dropping the oldest unverified mocked request: {}",
                            endpoint, capacity, dropped.getRequest());
                }
            }
        }

        /**
         * Takes the oldest buffered webhook of the endpoint that matches, waiting up to timeout
         */
        public Optional<BufferedWebhook> claim(final WebhookMatchStrategy matcher,
                                               final long deadline) throws InterruptedException {
            lock.lock();
            try {
                return awaitFirstMatching(matcher, deadline);
            } finally {
                lock.unlock();
            }
        }

        private Optional<BufferedWebhook> awaitFirstMatching(final WebhookMatchStrategy matcher,
                                                             final long deadline) throws InterruptedException {
            while (true) {
                Optional<BufferedWebhook> claimed = takeFirstMatching(matcher);
                if (claimed.isPresent()) {
                    return claimed;
                }
                long remaining = deadline - System.nanoTime();
                if (remaining <= 0L) {
                    return Optional.empty();
                }
                arrived.awaitNanos(remaining);
            }
        }

        /**
         * Webhooks are in arrival order, so releasing stops at the first one that is kept.
         */
        void releaseReceivedBefore(final OptionalLong oldestRunningStart) {
            lock.lock();
            try {
                while (!webhooks.isEmpty() && !receivedSince(webhooks.peekFirst(), oldestRunningStart)) {
                    BufferedWebhook released = webhooks.removeFirst();
                    if (released.releaseUnclaimed()) {
                        log.info("Scenario finished and nobody claimed the webhook, its sender gets {}: {}",
                                BufferedWebhook.NOT_CLAIMED_STATUS, released.getRequest());
                    }
                }
            } finally {
                lock.unlock();
            }
        }

        int size() {
            lock.lock();
            try {
                return webhooks.size();
            } finally {
                lock.unlock();
            }
        }

        private Optional<BufferedWebhook> takeFirstMatching(final WebhookMatchStrategy matcher) {
            Iterator<BufferedWebhook> iterator = webhooks.iterator();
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

        private static boolean receivedSince(final BufferedWebhook webhook, final OptionalLong start) {
            return start.isPresent() && webhook.getReceivedAtNanos() - start.getAsLong() >= 0;
        }
    }
}
