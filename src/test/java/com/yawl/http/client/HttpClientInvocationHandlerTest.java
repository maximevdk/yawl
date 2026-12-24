package com.yawl.http.client;

import com.yawl.annotations.GetMapping;
import com.yawl.annotations.HttpClient;
import com.yawl.annotations.PathParam;
import com.yawl.annotations.QueryParam;
import com.yawl.annotations.RequestHeader;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.lang.reflect.Type;

import static org.assertj.core.api.Assertions.assertThat;

class HttpClientInvocationHandlerTest {
    private final CapturingExecutor executor = new CapturingExecutor();
    private final TestClient client = (TestClient) Proxy.newProxyInstance(TestClient.class.getClassLoader(),
            new Class<?>[]{TestClient.class}, new HttpClientInvocationHandler(executor));

    @Test
    void invoke_requestHeader_usesNameFromAnnotation() {
        client.withHeader("secret");

        assertThat(executor.request.headers()).containsOnlyKeys("X-Api-Key").containsValue("secret");
    }

    @Test
    void invoke_pathParam_usesNameFromAnnotation() {
        client.withPathParam("123");

        assertThat(executor.request.pathParameters()).singleElement().satisfies(parameter -> {
            assertThat(parameter.name()).isEqualTo("user-id");
            assertThat(parameter.value()).isEqualTo("123");
        });
    }

    @Test
    void invoke_queryParam_usesNameFromAnnotation() {
        client.withQueryParam("10");

        assertThat(executor.request.queryParameters()).singleElement().satisfies(parameter -> {
            assertThat(parameter.name()).isEqualTo("page-size");
            assertThat(parameter.value()).isEqualTo("10");
        });
    }

    @Test
    void invoke_requestHeader_emptyName_usesParameterName() {
        client.withUnnamedHeader("secret");

        assertThat(executor.request.headers()).containsOnlyKeys("apiKey").containsValue("secret");
    }

    @Test
    void invoke_pathParam_emptyName_usesParameterName() {
        client.withUnnamedPathParam("123");

        assertThat(executor.request.pathParameters()).singleElement().satisfies(parameter -> {
            assertThat(parameter.name()).isEqualTo("userId");
            assertThat(parameter.value()).isEqualTo("123");
        });
    }

    @Test
    void invoke_queryParam_emptyName_usesParameterName() {
        client.withUnnamedQueryParam("10");

        assertThat(executor.request.queryParameters()).singleElement().satisfies(parameter -> {
            assertThat(parameter.name()).isEqualTo("pageSize");
            assertThat(parameter.value()).isEqualTo("10");
        });
    }

    @HttpClient(name = "testClient", url = "http://localhost")
    interface TestClient {
        @GetMapping(path = "/header")
        String withHeader(@RequestHeader(name = "X-Api-Key") String apiKey);

        @GetMapping(path = "/users/{user-id}")
        String withPathParam(@PathParam(name = "user-id") String userId);

        @GetMapping(path = "/query")
        String withQueryParam(@QueryParam(name = "page-size") String pageSize);

        @GetMapping(path = "/header")
        String withUnnamedHeader(@RequestHeader String apiKey);

        @GetMapping(path = "/users/{userId}")
        String withUnnamedPathParam(@PathParam String userId);

        @GetMapping(path = "/query")
        String withUnnamedQueryParam(@QueryParam String pageSize);
    }

    static class CapturingExecutor implements HttpExecutor {
        private HttpRequest request;

        @Override
        public <T> T execute(HttpRequest request, Type returnType) {
            this.request = request;
            return null;
        }
    }
}
