package com.example.demo.playlist.service;

import com.example.demo.playlist.model.Song;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PlaylistServiceTests {

    private PlaylistService playlistService;
    private Song songA;
    private Song songB;
    private Song songC;
    private Song songD;

    @BeforeEach
    void setUp() {
        playlistService = new PlaylistService();
        playlistService.clear(); // Clear the default pre-loaded mock data
        
        songA = new Song("A", "Song A", "Artist A", "Album A", 100, "urlA", "audioA");
        songB = new Song("B", "Song B", "Artist B", "Album B", 120, "urlB", "audioB");
        songC = new Song("C", "Song C", "Artist C", "Album C", 140, "urlC", "audioC");
        songD = new Song("D", "Song D", "Artist D", "Album D", 160, "urlD", "audioD");
    }

    @Test
    void testAddToEnd() {
        playlistService.addToEnd(songA);
        playlistService.addToEnd(songB);

        Map<String, Object> state = playlistService.getPlaylistState();
        List<Song> queue = (List<Song>) state.get("queue");

        assertEquals(2, queue.size());
        assertEquals("A", queue.get(0).getId());
        assertEquals("B", queue.get(1).getId());
        assertEquals(songA.getId(), ((Song) state.get("currentSong")).getId());
    }

    @Test
    void testPlayNext() {
        // Queue: A -> B -> C
        playlistService.addToEnd(songA);
        playlistService.addToEnd(songB);
        playlistService.addToEnd(songC);

        // Select B (index 1) to play
        playlistService.selectSong("B", 1);

        // Insert D to play next (after B)
        playlistService.playNext(songD);

        Map<String, Object> state = playlistService.getPlaylistState();
        List<Song> queue = (List<Song>) state.get("queue");

        // Expected Queue: A -> B -> D -> C
        assertEquals(4, queue.size());
        assertEquals("A", queue.get(0).getId());
        assertEquals("B", queue.get(1).getId());
        assertEquals("D", queue.get(2).getId());
        assertEquals("C", queue.get(3).getId());
        
        // Active song should still be B (index 1)
        Song currentSong = (Song) state.get("currentSong");
        assertEquals("B", currentSong.getId());
        assertEquals(1, state.get("currentIndex"));
    }

    @Test
    void testRemoveCurrent() {
        // Queue: A -> B -> C
        playlistService.addToEnd(songA);
        playlistService.addToEnd(songB);
        playlistService.addToEnd(songC);

        // Select B (index 1) to play
        playlistService.selectSong("B", 1);

        // Remove active song (B)
        playlistService.removeCurrent();

        Map<String, Object> state = playlistService.getPlaylistState();
        List<Song> queue = (List<Song>) state.get("queue");

        // Expected Queue: A -> C
        assertEquals(2, queue.size());
        assertEquals("A", queue.get(0).getId());
        assertEquals("C", queue.get(1).getId());
        
        // Active song should advance to C (index 1 of remaining list)
        Song currentSong = (Song) state.get("currentSong");
        assertEquals("C", currentSong.getId());
        assertEquals(1, state.get("currentIndex"));
    }

    @Test
    void testReorderHeadToMiddle() {
        // Queue: A -> B -> C -> D
        playlistService.addToEnd(songA);
        playlistService.addToEnd(songB);
        playlistService.addToEnd(songC);
        playlistService.addToEnd(songD);

        playlistService.selectSong("B", 1);

        // Move head (A, index 0) to index 2 (between C and D in original)
        // Link status:
        // Remaining: B -> C -> D
        // Inserting A at index 2 (which is before D, so between C and D)
        // Expected: B -> C -> A -> D
        playlistService.reorder(0, 2);

        Map<String, Object> state = playlistService.getPlaylistState();
        List<Song> queue = (List<Song>) state.get("queue");

        assertEquals(4, queue.size());
        assertEquals("B", queue.get(0).getId());
        assertEquals("C", queue.get(1).getId());
        assertEquals("A", queue.get(2).getId());
        assertEquals("D", queue.get(3).getId());

        // B should still be current, but its index shifted to 0
        assertEquals("B", ((Song) state.get("currentSong")).getId());
        assertEquals(0, state.get("currentIndex"));
    }

    @Test
    void testReorderTailToHead() {
        // Queue: A -> B -> C
        playlistService.addToEnd(songA);
        playlistService.addToEnd(songB);
        playlistService.addToEnd(songC);

        // Move tail (C, index 2) to head (index 0)
        // Expected: C -> A -> B
        playlistService.reorder(2, 0);

        Map<String, Object> state = playlistService.getPlaylistState();
        List<Song> queue = (List<Song>) state.get("queue");

        assertEquals(3, queue.size());
        assertEquals("C", queue.get(0).getId());
        assertEquals("A", queue.get(1).getId());
        assertEquals("B", queue.get(2).getId());
    }

    @Test
    void testBoundaryWrappingRepeatAll() {
        // Queue: A -> B
        playlistService.addToEnd(songA);
        playlistService.addToEnd(songB);
        playlistService.setRepeatMode("ALL");

        // Select B (index 1)
        playlistService.selectSong("B", 1);

        // Next song (should wrap to head - A)
        playlistService.next();
        Map<String, Object> state = playlistService.getPlaylistState();
        assertEquals("A", ((Song) state.get("currentSong")).getId());
        assertEquals(0, state.get("currentIndex"));

        // Prev song (should wrap to tail - B)
        playlistService.prev();
        state = playlistService.getPlaylistState();
        assertEquals("B", ((Song) state.get("currentSong")).getId());
        assertEquals(1, state.get("currentIndex"));
    }

    @Test
    void testBoundaryClampingRepeatNone() {
        // Queue: A -> B
        playlistService.addToEnd(songA);
        playlistService.addToEnd(songB);
        playlistService.setRepeatMode("NONE");

        // Select B (index 1)
        playlistService.selectSong("B", 1);

        // Next song (should end playing but remain on B)
        playlistService.next();
        Map<String, Object> state = playlistService.getPlaylistState();
        assertEquals("B", ((Song) state.get("currentSong")).getId());
        assertFalse((Boolean) state.get("isPlaying"));

        // Select A (index 0)
        playlistService.selectSong("A", 0);
        
        // Prev song (should clamp to A)
        playlistService.prev();
        state = playlistService.getPlaylistState();
        assertEquals("A", ((Song) state.get("currentSong")).getId());
    }

    @Test
    void testPlaybackHistory() {
        playlistService.addToEnd(songA);
        playlistService.addToEnd(songB);
        playlistService.addToEnd(songC);

        // Select A (adds to history)
        playlistService.selectSong("A", 0);
        
        // Select B (adds to history)
        playlistService.selectSong("B", 1);

        // Skip to next -> C (adds to history)
        playlistService.next();

        // Skip to prev -> B (adds to history)
        playlistService.prev();

        List<Song> history = playlistService.getHistory();

        // Expected history order: B -> C -> B -> A (most recent first)
        assertEquals(4, history.size());
        assertEquals("B", history.get(0).getId());
        assertEquals("C", history.get(1).getId());
        assertEquals("B", history.get(2).getId());
        assertEquals("A", history.get(3).getId());
    }

    @Test
    void testUserPlaylistStateIsolation() {
        playlistService.addToEnd("alice", songA);
        playlistService.addToEnd("alice", songB);
        
        playlistService.addToEnd("bob", songC);

        Map<String, Object> aliceState = playlistService.getPlaylistState("alice");
        Map<String, Object> bobState = playlistService.getPlaylistState("bob");

        List<Song> aliceQueue = (List<Song>) aliceState.get("queue");
        List<Song> bobQueue = (List<Song>) bobState.get("queue");

        // Alice: 3 default preloaded + A + B = 5 songs
        assertEquals(5, aliceQueue.size());
        assertEquals("A", aliceQueue.get(3).getId());
        
        // Bob: 3 default preloaded + C = 4 songs
        assertEquals(4, bobQueue.size());
        assertEquals("C", bobQueue.get(3).getId());
    }

    @Test
    void testAdminLibraryActions() {
        Song newSong = new Song("new_song_id", "Title New", "Artist New", "Album New", 300, "urlCover", "urlAudio");
        int initialSize = playlistService.getLibrary().size();
        
        playlistService.addSongToLibrary(newSong);
        assertEquals(initialSize + 1, playlistService.getLibrary().size());
        
        playlistService.deleteSongFromLibrary("new_song_id");
        assertEquals(initialSize, playlistService.getLibrary().size());
    }
}
