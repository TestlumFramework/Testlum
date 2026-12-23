package com.testlum.testing.framework.webhook;

import com.testlum.testing.framework.constant.ExceptionMessage;
import com.testlum.testing.framework.inbound.server.dto.InboundRequest;
import com.testlum.testing.framework.inbound.server.dto.InboundResponse;
import com.testlum.testing.framework.inbound.server.util.InboundResponseFactory;
import lombok.AccessLevel;
import lombok.Getter;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

/**
 * A received webhook waiting in {@link WebhookBuffer} for a <webhook> step.
 * <p>
 * The sender's connection stays open until the webhook is answered: by a <mock> as soon as it arrives,
 * by the <webhook> step that claims it with the step's status, or with 404 when the buffer releases it unclaimed.
 * The first answer is the one the sender gets.
 */
@Getter
public final class BufferedWebhook {

    public static final int NOT_CLAIMED_STATUS = 404;

    private final InboundRequest request;
    private final WebhookEndpoint endpoint;
    private final long receivedAtNanos;
    @Getter(AccessLevel.NONE)
    private final CompletableFuture<InboundResponse> answer = new CompletableFuture<>();

    public BufferedWebhook(final InboundRequest request, final WebhookEndpoint endpoint) {
        this.request = request;
        this.endpoint = endpoint;
        this.receivedAtNanos = System.nanoTime();
    }

    /**
     * Waits until the webhook is answered.
     * <p>
     * @return the response to send to the webhook sender
     */
    public InboundResponse awaitReply() {
        try {
            return answer.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            releaseUnclaimed();
            return answer.join();
        } catch (ExecutionException e) {
            throw new IllegalStateException(ExceptionMessage.WEBHOOK_REPLY_COMPLETED_EXCEPTIONALLY, e);
        }
    }

    public int awaitReplyStatus() {
        return awaitReply().getStatus();
    }

    /**
     * Answers with an empty response of the status unless the webhook is already answered.
     * <p>
     * @return the status that the sender gets
     */
    public int reply(final int status) {
        return reply(InboundResponseFactory.status(status)).getStatus();
    }

    /**
     * Answers with the response unless the webhook is already answered.
     * <p>
     * @return the response that the sender gets
     */
    public InboundResponse reply(final InboundResponse response) {
        answer.complete(response);
        return answer.join();
    }

    /**
     * Answers with 404 unless the webhook is already answered.
     * <p>
     * @return whether this call answered it
     */
    public boolean releaseUnclaimed() {
        return answer.complete(InboundResponseFactory.status(NOT_CLAIMED_STATUS));
    }

    public boolean isReplied() {
        return answer.isDone();
    }
}
