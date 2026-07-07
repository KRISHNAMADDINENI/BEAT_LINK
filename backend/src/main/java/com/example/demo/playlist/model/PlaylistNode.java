package com.example.demo.playlist.model;

public class PlaylistNode {
    public Song song;
    public PlaylistNode next;
    public PlaylistNode prev;

    public PlaylistNode(Song song) {
        this.song = song;
        this.next = null;
        this.prev = null;
    }
}
