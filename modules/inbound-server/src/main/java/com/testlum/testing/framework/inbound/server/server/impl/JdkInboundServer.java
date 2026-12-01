package com.testlum.testing.framework.inbound.server.server.impl;

import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.inbound.server.dto.InboundRequest;
import com.testlum.testing.framework.inbound.server.dto.InboundResponse;
import com.testlum.testing.framework.inbound.server.handler.InboundRequestHandler;
import com.testlum.testing.framework.inbound.server.server.InboundServer;
import com.testlum.testing.framework.inbound.server.util.InboundDtoMapper;
import com.testlum.testing.framework.inbound.server.util.InboundResponseFactory;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.time.Duration;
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

    private final boolean enabled;
    private final String host;
    private final int requestedPort;
    private final int maxThreads;
    private final InboundRequestHandler handler;

    private volatile HttpServer server; // server != null ? server is running : server is not running
    private volatile ThreadPoolExecutor executor;
    private volatile int boundPort = -1;
    private final InboundDtoMapper inboundDtoMapper = new InboundDtoMapper();

    public JdkInboundServer(final boolean enabled, final String host, final int requestedPort,
                            final int maxThreads, final InboundRequestHandler handler) {
        this.enabled = enabled;
        this.host = host == null ? "0.0.0.0" : host;
        this.requestedPort = requestedPort;
        this.maxThreads = maxThreads <= 0 ? DEFAULT_MAX_THREADS : maxThreads;
        this.handler = handler;
    }

    @Override
    public synchronized void start() {
        if (!enabled) {
            throw new DefaultFrameworkException("Inbound server is disabled. "
                    + "Please, enable it in the global config file.");
        }
        if (server != null) {
            return;
        }
        HttpServer httpServer = startHttpServer();
        this.server = httpServer;
        this.boundPort = httpServer.getAddress().getPort();
        logServerStarted();
    }

    private HttpServer startHttpServer() {
        try {
            HttpServer httpServer = HttpServer.create(new InetSocketAddress(host, requestedPort), 0);
            httpServer.createContext("/", this::dispatch);
            httpServer.setExecutor(buildExecutor());
            httpServer.start();
            return httpServer;
        } catch (IOException e) {
            throw new DefaultFrameworkException("Failed to start inbound server on " + host + ":" + requestedPort, e);
        }
    }

    private void logServerStarted() {
        String displayHost = "0.0.0.0".equals(host) ? "localhost" : host;
        log.info("============================================================");
        log.info(" Testlum inbound HTTP server STARTED");
        log.info("   listening on http://" + displayHost + ":" + boundPort);
        log.info("   (routed by URL path to webhook integrations; unknown paths get 404)");
        log.info("============================================================");
    }

    private void dispatch(final HttpExchange httpExchange) {
        InboundResponse response = handleSafely(httpExchange);
        try {
            writeResponse(httpExchange, response);
        } catch (IOException e) {
            log.warn("Failed to write inbound response for {} {}: {}",
                    httpExchange.getRequestMethod(), httpExchange.getRequestURI(), e.getMessage());
        } finally {
            httpExchange.close();
        }
    }

    private InboundResponse handleSafely(final HttpExchange httpExchange) {
        try {
            InboundRequest request = inboundDtoMapper.toRequest(httpExchange);
            InboundResponse response = handler.handle(request);
            return response == null ? InboundResponseFactory.internalError("handler returned null") : response;
        } catch (Exception e) {
            log.error("Inbound request handler failed for {} {}",
                    httpExchange.getRequestMethod(), httpExchange.getRequestURI(), e);
            return InboundResponseFactory.internalError("handler throws error: " + e.getMessage());
        }
    }

    private ThreadPoolExecutor buildExecutor() {
        ThreadFactory threadFactory = new ThreadFactory() {

            private final AtomicLong threadNumber = new AtomicLong();

            @Override
            public Thread newThread(final Runnable r) {
                Thread newThread = new Thread(r, "testlum-inbound-server-thread-" + threadNumber.incrementAndGet());
                newThread.setDaemon(true);
                return newThread;
            }
        };
        ThreadPoolExecutor threadPoolExecutor = new ThreadPoolExecutor(0, maxThreads,
                IDLE_THREAD_KEEP_ALIVE_SECONDS, TimeUnit.SECONDS, new SynchronousQueue<>(), threadFactory);
        this.executor = threadPoolExecutor;
        return threadPoolExecutor;
    }

    private void writeResponse(final HttpExchange httpExchange, final InboundResponse response) throws IOException {
        Headers responseHeaders = httpExchange.getResponseHeaders();
        responseHeaders.putAll(response.getHeaders());

        byte[] body = response.getBody();

        long contentLength = (body.length == 0) ? -1 : body.length;
        httpExchange.sendResponseHeaders(response.getStatus(), contentLength);

        if (body.length > 0) {
            try (OutputStream outputStream = httpExchange.getResponseBody()) {
                outputStream.write(body);
            }
        }
    }


    @Override
    public void stop(final Duration grace) {
        if (server == null) {
            return;
        }
        int graceSeconds = (int) Math.max(0, grace == null ? 0 : grace.getSeconds());
        try {
            server.stop(graceSeconds);
        } finally {
            shutdownExecutor(graceSeconds);
        }
        server = null;
        executor = null;
    }

    private void shutdownExecutor(final int graceSeconds) {
        if (executor == null) {
            return;
        }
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

    @Override
    public int getPort() {
        return boundPort;
    }

    @Override
    public String getHost() {
        return host;
    }

    @Override
    public boolean isRunning() {
        return server != null;
    }
}
