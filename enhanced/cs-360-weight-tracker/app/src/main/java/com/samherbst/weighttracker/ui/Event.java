package com.samherbst.weighttracker.ui;

/**
 * Wraps a one-time UI event (a toast, a navigation, a dialog) sent through LiveData.
 *
 * <p>LiveData re-delivers its latest value when an observer re-subscribes, for example
 * after a screen rotation. Without this wrapper, rotating the phone would show the last
 * toast again or navigate twice. The content can be taken only once.
 */
public final class Event<T> {

    private final T content;
    private boolean handled;

    public Event(T content) {
        this.content = content;
    }

    /** Returns the content the first time it is called, then null. */
    public synchronized T getContentIfNotHandled() {
        if (handled) {
            return null;
        }
        handled = true;
        return content;
    }

    /** Returns the content whether or not it has been handled; used by tests. */
    public T peekContent() {
        return content;
    }
}
