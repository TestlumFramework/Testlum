package com.testlum.testing.framework.webhook;

import com.testlum.testing.framework.inbound.server.dto.InboundRequest;
import lombok.Getter;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

/**
 * A received webhook waiting in {@link WebhookBuffer} for a <webhook> step.
 * <p>
 * The sender's connection stays open until a step claims the webhook and replies with its status,
 * or until the buffer releases the webhook unclaimed and replies with 404.
 */
@Getter
public final class BufferedWebhook {

    public static final int NOT_CLAIMED_STATUS = 404;

    private final InboundRequest request;
    private final WebhookEndpoint endpoint;
    private final long receivedAtNanos;
    private final CompletableFuture<Integer> replyStatus = new CompletableFuture<>();

    public BufferedWebhook(final InboundRequest request, final WebhookEndpoint endpoint) {
        this.request = request;
        this.endpoint = endpoint;
        this.receivedAtNanos = System.nanoTime();
    }

    /**
     * Waits until a step replies or the buffer releases the webhook.
     * <p>
     * @return the status to send to the webhook sender
     */
    public int awaitReplyStatus() {
        try {
            return replyStatus.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return releaseUnclaimed();
        } catch (ExecutionException e) {
            throw new IllegalStateException("Reply status of a webhook is never completed exceptionally", e);
        }
    }

    /**
     * Sets the reply status unless it is already decided.
     * <p>
     * @return the status that the sender gets
     */
    public int reply(final int status) {
        replyStatus.complete(status);
        return replyStatus.join();
    }

    public int releaseUnclaimed() {
        return reply(NOT_CLAIMED_STATUS);
    }

    public boolean isReplied() {
        return replyStatus.isDone();
    }
}
