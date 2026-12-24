package com.yawl;

import com.yawl.annotations.GetMapping;
import com.yawl.annotations.WebController;
import com.yawl.common.JsonHttpResponseWriter;
import com.yawl.exception.BadRequestExceptionResolver;
import com.yawl.exception.MissingRequiredParameterException;
import com.yawl.exception.RouteNotFoundExceptionResolver;
import com.yawl.http.ServletRequestArgumentResolver;
import com.yawl.http.model.HttpMethod;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DispatcherServletTest {
    private final DispatcherServlet servlet = new DispatcherServlet();

    @BeforeEach
    void setUp() throws Exception {
        var context = MockApplicationContextFactory.mockContext();
        context.register("jsonHttpResponseWriter", new JsonHttpResponseWriter(JsonMapper.builder().build()));
        context.register("argumentResolver", new ServletRequestArgumentResolver(List.of()));
        context.register("routeNotFoundExceptionResolver", new RouteNotFoundExceptionResolver());
        context.register("badRequestExceptionResolver", new BadRequestExceptionResolver());
        context.register("testController", new TestController());

        servlet.init(new MockHttpServletConfig(context));
    }

    @Test
    void service_existingRoute_writesResult() throws Exception {
        var response = get("/test/ok");

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getWrittenContent()).contains("hello");
    }

    @Test
    void service_unknownRoute_returnsNotFound() throws Exception {
        var response = get("/test/unknown");

        assertThat(response.getStatus()).isEqualTo(404);
        assertThat(response.getWrittenContent()).contains("Route GET:/test/unknown not found");
    }

    @Test
    void service_controllerThrowsUnresolvedException_returnsGenericErrorWithoutLeakingMessage() throws Exception {
        var response = get("/test/unresolved");

        assertThat(response.getStatus()).isEqualTo(500);
        assertThat(response.getWrittenContent())
                .contains("Something went wrong")
                .doesNotContain("secret");
    }

    @Test
    void service_controllerThrowsResolvableException_usesMatchingResolver() throws Exception {
        var response = get("/test/resolvable");

        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getWrittenContent()).contains("Required parameter 'id' not found");
    }

    private MockHttpServletResponse get(String uri) throws Exception {
        var request = new MockHttpServletRequest();
        request.setMethod(HttpMethod.GET);
        request.setRequestUri(uri);

        var response = new MockHttpServletResponse();
        servlet.service(request, response);
        return response;
    }

    @WebController(path = "test")
    static class TestController {
        @GetMapping(path = "/ok")
        public String ok() {
            return "hello";
        }

        @GetMapping(path = "/unresolved")
        public String unresolved() {
            throw new IllegalStateException("secret");
        }

        @GetMapping(path = "/resolvable")
        public String resolvable() {
            throw MissingRequiredParameterException.of("id");
        }
    }
}
