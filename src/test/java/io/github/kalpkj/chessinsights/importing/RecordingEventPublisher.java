package io.github.kalpkj.chessinsights.importing;

import java.util.ArrayList;
import java.util.List;

import org.springframework.context.ApplicationEventPublisher;

/** A spy: keeps every event it's given, so a test can check what was announced. */
class RecordingEventPublisher implements ApplicationEventPublisher {

    private final List<Object> published = new ArrayList<>();

    @Override
    public void publishEvent(Object event) {
        published.add(event);
    }

    List<Object> published() {
        return published;
    }

    void clear() {
        published.clear();
    }
}
