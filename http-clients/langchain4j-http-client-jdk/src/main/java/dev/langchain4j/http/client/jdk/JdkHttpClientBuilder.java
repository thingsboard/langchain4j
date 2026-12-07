package dev.langchain4j.http.client.jdk;

import dev.langchain4j.http.client.HttpClientBuilder;

import java.time.Duration;
import java.util.concurrent.Executor;

public class JdkHttpClientBuilder implements HttpClientBuilder {

    private java.net.http.HttpClient.Builder httpClientBuilder;
    private Duration connectTimeout;
    private Duration readTimeout;
    private Executor responseHandlerExecutor;

    public java.net.http.HttpClient.Builder httpClientBuilder() {
        return httpClientBuilder;
    }

    public JdkHttpClientBuilder httpClientBuilder(java.net.http.HttpClient.Builder httpClientBuilder) {
        this.httpClientBuilder = httpClientBuilder;
        return this;
    }

    @Override
    public Duration connectTimeout() {
        return connectTimeout;
    }

    @Override
    public JdkHttpClientBuilder connectTimeout(Duration connectTimeout) {
        this.connectTimeout = connectTimeout;
        return this;
    }

    @Override
    public Duration readTimeout() {
        return readTimeout;
    }

    @Override
    public JdkHttpClientBuilder readTimeout(Duration readTimeout) {
        this.readTimeout = readTimeout;
        return this;
    }

    public Executor responseHandlerExecutor() {
        return responseHandlerExecutor;
    }

    /**
     * Sets the executor that handles streamed (server-sent events) responses: it parses the response and calls the
     * {@link dev.langchain4j.http.client.sse.ServerSentEventListener}, so it is also where the code behind
     * the listener blocks, for example while a tool runs.
     * <p>
     * One task handles a response for as long as its stream lasts, so the executor must not limit how many tasks run
     * at once. It is separate from the executor of the {@link java.net.http.HttpClient}, which delivers the bytes
     * that these tasks wait for.
     * <p>
     * By default, each streamed response is handled by a virtual thread, or by a platform thread before Java 21.
     *
     * @param responseHandlerExecutor the executor that handles streamed responses
     * @return {@code this}
     */
    public JdkHttpClientBuilder responseHandlerExecutor(Executor responseHandlerExecutor) {
        this.responseHandlerExecutor = responseHandlerExecutor;
        return this;
    }

    @Override
    public JdkHttpClient build() {
        return new JdkHttpClient(this);
    }
}
