package com.yawl.events;

import com.yawl.annotations.EventListener;
import com.yawl.beans.ApplicationContext;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EventRegistryTest {
    private final EventRegistry registry = new EventRegistry();

    @Test
    void publish_onlyInvokesListenersOfPublishedEventType() {
        var listener = new RecordingListener();
        registry.registerListeners(listener);

        var event = new ApplicationEvent.RouteRegistryInitialized(List.of());
        registry.publish(event);
        registry.publish(new ApplicationEvent.ApplicationContextInitialized(new ApplicationContext()));

        assertThat(listener.events).containsExactly(event);
    }

    @Test
    void registerListeners_withoutParameters_throws() {
        assertThatThrownBy(() -> registry.registerListeners(new NoParameterListener()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("exactly 1 parameter");
    }

    @Test
    void registerListeners_withMultipleParameters_throws() {
        assertThatThrownBy(() -> registry.registerListeners(new TwoParameterListener()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("exactly 1 parameter");
    }

    @Test
    void registerListeners_withNonEventParameter_throws() {
        assertThatThrownBy(() -> registry.registerListeners(new NonEventListener()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must implement Event");
    }

    @Test
    void publish_throwingListener_doesNotStopOtherListeners() {
        var throwing = new ThrowingListener();
        var recording = new RecordingListener();
        registry.registerListeners(throwing);
        registry.registerListeners(recording);

        var event = new ApplicationEvent.RouteRegistryInitialized(List.of());

        assertThatCode(() -> registry.publish(event)).doesNotThrowAnyException();
        assertThat(throwing.invoked).isTrue();
        assertThat(recording.events).containsExactly(event);
    }

    static class RecordingListener {
        private final List<Event> events = new ArrayList<>();

        @EventListener
        void on(ApplicationEvent.RouteRegistryInitialized event) {
            events.add(event);
        }
    }

    static class ThrowingListener {
        private boolean invoked;

        @EventListener
        void on(ApplicationEvent.RouteRegistryInitialized event) {
            invoked = true;
            throw new IllegalStateException("boom");
        }
    }

    static class NoParameterListener {
        @EventListener
        void on() {
        }
    }

    static class TwoParameterListener {
        @EventListener
        void on(ApplicationEvent.RouteRegistryInitialized event, String other) {
        }
    }

    static class NonEventListener {
        @EventListener
        void on(String event) {
        }
    }
}
