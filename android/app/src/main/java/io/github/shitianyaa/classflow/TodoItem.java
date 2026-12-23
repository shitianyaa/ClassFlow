package io.github.shitianyaa.classflow;

public class TodoItem {

    public final long id;
    public final String content;
    public final boolean done;

    public TodoItem(long id, String content, boolean done) {
        this.id = id;
        this.content = content == null ? "" : content;
        this.done = done;
    }
}
