package com.testlum.testing.framework.inbound.server.server.impl;

import com.testlum.log.Color;
import com.testlum.log.table.Align;
import com.testlum.log.table.TableBuilder;
import com.testlum.testing.framework.constant.LogMessage;
import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.inbound.server.dto.InboundResponse;
import com.testlum.testing.framework.inbound.server.handler.InboundRequestHandler;
import com.testlum.testing.framework.inbound.server.server.InboundServer;
import com.testlum.testing.framework.inbound.server.util.InboundDtoMapper;
import com.testlum.testing.framework.inbound.server.util.InboundResponseFactory;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Implementation of @{link InboundServer} using {@code com.sun.net.httpserver.HttpServer}.
 */
@Slf4j
public class JdkInboundServer implements InboundServer {

    private static final int DEFAULT_MAX_THREADS = 10;
    private static final long IDLE_THREAD_KEEP_ALIVE_SECONDS = 60L;
    private static final String DEFAULT_HOST = "0.0.0.0";
    private static final String LOOPBACK_HOST = "127.0.0.1";
    private static final String THREAD_NAME_PREFIX = "testlum-inbound-server-thread-";

    private final boolean enabled;
    private final String host;
    private final int requestedPort;
    private final int maxThreads;
    private final InboundRequestHandler handler;
    private final InboundDtoMapper inboundDtoMapper = new InboundDtoMapper();

    private volatile Running running;

    public JdkInboundServer(final boolean enabled, final String host, final int requestedPort,
                            final int maxThreads, final InboundRequestHandler handler) {
        this.enabled = enabled;
        this.host = host == null ? DEFAULT_HOST : host;
        this.requestedPort = requestedPort;
        this.maxThreads = maxThreads <= 0 ? DEFAULT_MAX_THREADS : maxThreads;
        this.handler = Objects.requireNonNull(handler, "handler");
    }

    @Override
    public synchronized void start() {
        if (!enabled) {
            throw new DefaultFrameworkException("Inbound server is disabled. "
                    + "Please, enable it in the global config file.");
        }
        if (running != null) {
            return;
        }
        Running started = startServer();
        this.running = started;
        logServerStarted(started);
    }

    @Override
    public synchronized void stop(final Duration grace) {
        Running current = this.running;
        if (current == null) {
            return;
        }
        this.running = null;
        current.stop(toGraceSeconds(grace));
    }

    @Override
    public boolean isRunning() {
        return running != null;
    }

    @Override
    public String getHost() {
        return host;
    }

    @Override
    public int getPort() {
        Running current = this.running;
        return current == null ? -1 : current.port();
    }

    @Override
    public String getLocalUrl() {
        Running current = this.running;
        if (current == null) {
            throw new DefaultFrameworkException("Inbound server is not running");
        }
        return localUrl(current);
    }

    private Running startServer() {
        HttpServer httpServer;
        try {
            httpServer = HttpServer.create(new InetSocketAddress(host, requestedPort), 0);
        } catch (IOException e) {
            throw new DefaultFrameworkException("Failed to start inbound server on " + host + ":" + requestedPort, e);
        }
        ExecutorService executor = newExecutor();
        httpServer.createContext("/", this::dispatch);
        httpServer.setExecutor(executor);
        httpServer.start();
        return new Running(httpServer, executor, httpServer.getAddress().getPort());
    }

    private ExecutorService newExecutor() {
        AtomicLong threadNumber = new AtomicLong();
        ThreadFactory threadFactory = runnable -> {
            Thread thread = new Thread(runnable, THREAD_NAME_PREFIX + threadNumber.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
        return new ThreadPoolExecutor(
                0, maxThreads, IDLE_THREAD_KEEP_ALIVE_SECONDS, TimeUnit.SECONDS,
                new SynchronousQueue<>(), threadFactory);
    }

    private String localUrl(final Running running) {
        boolean wildcard = running.server().getAddress().getAddress().isAnyLocalAddress();
        return "http://" + (wildcard ? LOOPBACK_HOST : host) + ":" + running.port();
    }

    private void logServerStarted(final Running started) {
        String table = TableBuilder.grid(LogMessage.INBOUND_SERVER_TABLE_TITLE)
                .columnCount(2)
                .row(LogMessage.INBOUND_SERVER_TABLE_LISTENING_ROW, localUrl(started))
                .row(LogMessage.INBOUND_SERVER_TABLE_MAX_THREADS_ROW, maxThreads)
                .footer(LogMessage.INBOUND_SERVER_TABLE_FOOTER)
                .align(Align.LEFT)
                .color(Color.GREEN)
                .build();
        log.info(table);
    }

    private void dispatch(final HttpExchange httpExchange) {
        try {
            writeResponse(httpExchange, handleSafely(httpExchange));
        } catch (IOException e) {
            log.warn("Failed to write inbound response for {} {}: {}",
                    httpExchange.getRequestMethod(), httpExchange.getRequestURI(), e.getMessage());
        } finally {
            httpExchange.close();
        }
    }

    private InboundResponse handleSafely(final HttpExchange httpExchange) {
        try {
            InboundResponse response = handler.handle(inboundDtoMapper.toRequest(httpExchange));
            return response == null ? InboundResponseFactory.internalError("handler returned null") : response;
        } catch (Exception e) {
            log.error("Inbound request handler failed for {} {}",
                    httpExchange.getRequestMethod(), httpExchange.getRequestURI(), e);
            return InboundResponseFactory.internalError("handler throws error: " + e.getMessage());
        }
    }

    private void writeResponse(final HttpExchange httpExchange, final InboundResponse response) throws IOException {
        httpExchange.getResponseHeaders().putAll(response.getHeaders());
        byte[] body = response.getBody();
        httpExchange.sendResponseHeaders(response.getStatus(), body.length == 0 ? -1 : body.length);
        if (body.length > 0) {
            try (OutputStream outputStream = httpExchange.getResponseBody()) {
                outputStream.write(body);
            }
        }
    }

    private static int toGraceSeconds(final Duration grace) {
        if (grace == null || grace.isNegative()) {
            return 0;
        }
        return (int) Math.min(grace.getSeconds(), Integer.MAX_VALUE);
    }

    private record Running(HttpServer server, ExecutorService executor, int port) {

        private void stop(final int graceSeconds) {
            try {
                server.stop(graceSeconds);
            } finally {
                shutdownExecutor(graceSeconds);
            }
        }

        private void shutdownExecutor(final int graceSeconds) {
            executor.shutdown();
            try {
                if (!executor.awaitTermination(graceSeconds + 1L, TimeUnit.SECONDS)) {
                    executor.shutdownNow();
                }
            } catch (InterruptedException e) {
                executor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }
}
