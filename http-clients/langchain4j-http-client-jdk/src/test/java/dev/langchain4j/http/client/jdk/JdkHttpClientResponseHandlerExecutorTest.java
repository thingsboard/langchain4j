package dev.langchain4j.http.client.jdk;

import static dev.langchain4j.http.client.HttpMethod.GET;
import static java.nio.charset.StandardCharsets.UTF_8;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import dev.langchain4j.exception.HttpException;
import dev.langchain4j.http.client.HttpClient;
import dev.langchain4j.http.client.HttpRequest;
import dev.langchain4j.http.client.SuccessfulHttpResponse;
import dev.langchain4j.http.client.sse.DefaultServerSentEventParser;
import dev.langchain4j.http.client.sse.ServerSentEvent;
import dev.langchain4j.http.client.sse.ServerSentEventListener;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinWorkerThread;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class JdkHttpClientResponseHandlerExecutorTest {

    private static final String CONFIGURED_THREAD_PREFIX = "test-response-handler-";
    private static final List<String> STREAMED_RESPONSE_CALLS =
            List.of("onOpen", "onEvent one", "onEvent two", "onClose");

    private HttpServer server;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/events", exchange -> respond(exchange, 200, "data: one\n\ndata: two\n\n"));
        server.createContext("/failure", exchange -> respond(exchange, 500, "broken"));
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void should_handle_streamed_response_on_configured_executor() throws Exception {
        RecordingListener listener = execute(clientWithConfiguredExecutor(), request("/events"));

        assertThat(listener.calls).isEqualTo(STREAMED_RESPONSE_CALLS);
        assertHandledByOneConfiguredThread(listener);
    }

    @Test
    void should_report_unsuccessful_response_on_configured_executor() throws Exception {
        RecordingListener listener = execute(clientWithConfiguredExecutor(), request("/failure"));

        assertThat(listener.calls).containsExactly("onError");
        assertThat(listener.errors).singleElement().isInstanceOfSatisfying(HttpException.class, exception -> {
            assertThat(exception.statusCode()).isEqualTo(500);
            assertThat(exception.getMessage()).isEqualTo("broken");
        });
        assertHandledByOneConfiguredThread(listener);
    }

    @Test
    void should_report_failed_request_on_configured_executor() throws Exception {
        HttpRequest request = request("/events");
        server.stop(0);

        RecordingListener listener = execute(clientWithConfiguredExecutor(), request);

        assertThat(listener.calls).containsExactly("onError");
        assertHandledByOneConfiguredThread(listener);
    }

    @Test
    void should_handle_streamed_response_outside_common_pool_by_default() throws Exception {
        RecordingListener listener = execute(JdkHttpClient.builder().build(), request("/events"));

        assertThat(listener.calls).isEqualTo(STREAMED_RESPONSE_CALLS);
        assertThat(listener.threads).singleElement().isNotInstanceOf(ForkJoinWorkerThread.class);
    }

    @Test
    void should_handle_streamed_response_while_more_listeners_block_than_common_pool_has_workers() throws Exception {
        HttpClient client = JdkHttpClient.builder().build();
        int blockedCount = ForkJoinPool.getCommonPoolParallelism() + 1;
        CountDownLatch blocked = new CountDownLatch(blockedCount);
        CountDownLatch release = new CountDownLatch(1);
        List<RecordingListener> blockedListeners = new ArrayList<>();
        try {
            for (int i = 0; i < blockedCount; i++) {
                RecordingListener blockedListener = new RecordingListener() {
                    @Override
                    public void onOpen(SuccessfulHttpResponse response) {
                        blocked.countDown();
                        awaitQuietly(release);
                        super.onOpen(response);
                    }
                };
                blockedListeners.add(blockedListener);
                client.execute(request("/events"), new DefaultServerSentEventParser(), blockedListener);
            }
            assertThat(blocked.await(30, SECONDS))
                    .as("every blocked listener got a thread of its own")
                    .isTrue();

            RecordingListener listener = execute(client, request("/events"));

            assertThat(listener.calls).isEqualTo(STREAMED_RESPONSE_CALLS);
        } finally {
            release.countDown();
        }
        for (RecordingListener blockedListener : blockedListeners) {
            assertThat(blockedListener.finished.await(10, SECONDS)).isTrue();
            assertThat(blockedListener.calls).isEqualTo(STREAMED_RESPONSE_CALLS);
        }
    }

    @Test
    void should_handle_streamed_response_in_calling_thread_when_executor_rejects() throws Exception {
        HttpClient client = JdkHttpClient.builder()
                .responseHandlerExecutor(command -> {
                    throw new RejectedExecutionException("shut down");
                })
                .build();

        RecordingListener listener = execute(client, request("/events"));

        assertThat(listener.calls).isEqualTo(STREAMED_RESPONSE_CALLS);
    }

    private static RecordingListener execute(HttpClient client, HttpRequest request) throws InterruptedException {
        RecordingListener listener = new RecordingListener();
        client.execute(request, new DefaultServerSentEventParser(), listener);
        assertThat(listener.finished.await(10, SECONDS))
                .as("the listener heard how the request ended")
                .isTrue();
        return listener;
    }

    private static void assertHandledByOneConfiguredThread(RecordingListener listener) {
        assertThat(listener.threads)
                .singleElement()
                .satisfies(thread -> assertThat(thread.getName()).startsWith(CONFIGURED_THREAD_PREFIX));
    }

    private static HttpClient clientWithConfiguredExecutor() {
        AtomicInteger counter = new AtomicInteger();
        return JdkHttpClient.builder()
                .responseHandlerExecutor(command -> {
                    Thread thread = new Thread(command, CONFIGURED_THREAD_PREFIX + counter.incrementAndGet());
                    thread.setDaemon(true);
                    thread.start();
                })
                .build();
    }

    private HttpRequest request(String path) {
        return HttpRequest.builder()
                .method(GET)
                .url("http://localhost:" + server.getAddress().getPort() + path)
                .build();
    }

    private static void respond(HttpExchange exchange, int statusCode, String body) throws IOException {
        byte[] bytes = body.getBytes(UTF_8);
        exchange.getResponseHeaders().add("Content-Type", statusCode == 200 ? "text/event-stream" : "text/plain");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private static void awaitQuietly(CountDownLatch latch) {
        try {
            latch.await(60, SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static class RecordingListener implements ServerSentEventListener {

        final List<String> calls = new CopyOnWriteArrayList<>();
        final Set<Thread> threads = ConcurrentHashMap.newKeySet();
        final List<Throwable> errors = new CopyOnWriteArrayList<>();
        final CountDownLatch finished = new CountDownLatch(1);

        @Override
        public void onOpen(SuccessfulHttpResponse response) {
            record("onOpen");
        }

        @Override
        public void onEvent(ServerSentEvent event) {
            record("onEvent " + event.data());
        }

        @Override
        public void onError(Throwable throwable) {
            errors.add(throwable);
            record("onError");
            finished.countDown();
        }

        @Override
        public void onClose() {
            record("onClose");
            finished.countDown();
        }

        private void record(String call) {
            calls.add(call);
            threads.add(Thread.currentThread());
        }
    }
}
