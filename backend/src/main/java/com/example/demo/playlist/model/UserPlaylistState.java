package com.example.demo.playlist.model;

import java.util.ArrayList;
import java.util.List;

public class UserPlaylistState {
    private PlaylistNode head = null;
    private PlaylistNode tail = null;
    private PlaylistNode current = null;
    private String repeatMode = "NONE";
    private boolean isPlaying = false;
    private final List<Song> history = new ArrayList<>();

    public UserPlaylistState() {}

    public PlaylistNode getHead() {
        return head;
    }

    public void setHead(PlaylistNode head) {
        this.head = head;
    }

    public PlaylistNode getTail() {
        return tail;
    }

    public void setTail(PlaylistNode tail) {
        this.tail = tail;
    }

    public PlaylistNode getCurrent() {
        return current;
    }

    public void setCurrent(PlaylistNode current) {
        this.current = current;
    }

    public String getRepeatMode() {
        return repeatMode;
    }

    public void setRepeatMode(String repeatMode) {
        this.repeatMode = repeatMode;
    }

    public boolean isPlaying() {
        return isPlaying;
    }

    public void setPlaying(boolean playing) {
        isPlaying = playing;
    }

    public List<Song> getHistory() {
        return history;
    }
}
