package com.muda.assistant;

public class Message {
    private String text;
    private boolean isUser;
    private boolean isPartial;

    public Message(String text, boolean isUser) {
        this(text, isUser, false);
    }

    public Message(String text, boolean isUser, boolean isPartial) {
        this.text = text;
        this.isUser = isUser;
        this.isPartial = isPartial;
    }

    public String getText() {
        return text;
    }

    public boolean isUser() {
        return isUser;
    }

    public boolean isPartial() {
        return isPartial;
    }

    public void setText(String text) {
        this.text = text;
    }

    public void setPartial(boolean partial) {
        isPartial = partial;
    }
}