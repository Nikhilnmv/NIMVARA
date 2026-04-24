package com.nimvara.focus.event;

import lombok.Getter;
import org.springframework.context.ApplicationEvent;

@Getter
public class FocusSessionCompletedEvent extends ApplicationEvent {

    private final Long focusSessionId;
    private final Long userId;

    public FocusSessionCompletedEvent(Object source, Long focusSessionId, Long userId) {
        super(source);
        this.focusSessionId = focusSessionId;
        this.userId = userId;
    }
}
