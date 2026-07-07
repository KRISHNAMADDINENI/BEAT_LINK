package com.example.demo.playlist.service;

import com.example.demo.playlist.model.PlaylistNode;
import com.example.demo.playlist.model.Song;
import com.example.demo.playlist.model.User;
import com.example.demo.playlist.model.UserSession;
import com.example.demo.playlist.model.UserPlaylistState;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.UUID;

@Service
public class PlaylistService {
    // Global available library of songs
    private final List<Song> library = new ArrayList<>();

    // User authentication lists and active sessions
    private final List<User> users = new ArrayList<>();
    private final Map<String, UserSession> activeSessions = new ConcurrentHashMap<>();

    // Maps each username to their personal playlist state (history, queue pointers)
    private final Map<String, UserPlaylistState> userStates = new ConcurrentHashMap<>();

    public PlaylistService() {
        // Pre-loaded Michael Jackson classic hits (referenced locally to avoid ISP blockages)
        library.add(new Song(
            "1", 
            "Beat It", 
            "Michael Jackson", 
            "Thriller", 
            258, 
            "https://images.unsplash.com/photo-1511671782779-c97d3d27a1d4?w=300&auto=format&fit=crop&q=60", 
            "http://localhost:8082/songs/beatit.mp3"
        ));
        library.add(new Song(
            "2", 
            "Smooth Criminal", 
            "Michael Jackson", 
            "Thriller", 
            363, 
            "https://images.unsplash.com/photo-1470225620780-dba8ba36b745?w=300&auto=format&fit=crop&q=60", 
            "http://localhost:8082/songs/Smooth_Criminal.mp3"
        ));
        library.add(new Song(
            "3", 
            "Legend", 
            "DSP", 
            "Thriller", 
            363, 
            "https://naasongs.com.co/wp-content/uploads/2018/05/Legend-2014jpeg.jpg", 
            "http://localhost:8082/songs/Legend.mp3"
        ));
        library.add(new Song(
            "4", 
            "Animal", 
            "Sonu Nigam", 
            "Violence", 
            363, 
            "https://naa-songs.com/wp-content/uploads/2025/07/ANIMAL-TELUGU-Telugu-2023-20231125141003-500x500-1.jpg", 
            "http://localhost:8082/songs/Animal.mp3"
        ));
        library.add(new Song(
            "5", 
            "Nnnaku Prematho", 
            "DSP", 
            "Thriller", 
            363, 
            "https://naasongs.com.co/wp-content/uploads/2018/05/Nannaku-Prematho-2015.jpg", 
            "http://localhost:8082/songs/Follow.mp3"
        ));





        // Create default out-of-the-box users
        users.add(new User("admin", "admin", "ADMIN"));
        users.add(new User("user", "user", "USER"));
    }

    // --- Authentication Logic ---

    public synchronized UserSession register(String username, String password, String role) {
        if (username == null || username.trim().isEmpty() || password == null || password.trim().isEmpty()) {
            throw new IllegalArgumentException("Username and password cannot be empty");
        }
        for (User u : users) {
            if (u.getUsername().equalsIgnoreCase(username)) {
                throw new IllegalArgumentException("Username already exists");
            }
        }
        String cleanRole = "ADMIN".equalsIgnoreCase(role) ? "ADMIN" : "USER";
        User newUser = new User(username.trim(), password, cleanRole);
        users.add(newUser);
        return login(username, password);
    }

    public synchronized UserSession login(String username, String password) {
        User found = null;
        for (User u : users) {
            if (u.getUsername().equalsIgnoreCase(username) && u.getPassword().equals(password)) {
                found = u;
                break;
            }
        }
        if (found == null) {
            throw new IllegalArgumentException("Invalid username or password");
        }
        String token = UUID.randomUUID().toString();
        UserSession session = new UserSession(token, found.getUsername(), found.getRole());
        activeSessions.put(token, session);
        return session;
    }

    public UserSession validateToken(String token) {
        if (token == null) return null;
        if (token.startsWith("Bearer ")) {
            token = token.substring(7);
        }
        return activeSessions.get(token);
    }

    public synchronized List<Map<String, String>> getUsersList() {
        List<Map<String, String>> list = new ArrayList<>();
        for (User u : users) {
            Map<String, String> map = new HashMap<>();
            map.put("username", u.getUsername());
            map.put("role", u.getRole());
            list.add(map);
        }
        return list;
    }

    // --- State Resolution Logic ---

    public synchronized UserPlaylistState getOrCreateState(String username) {
        String key = (username == null || username.trim().isEmpty()) ? "default_user" : username.trim();
        return userStates.computeIfAbsent(key, k -> {
            UserPlaylistState state = new UserPlaylistState();
            // Populate default mock playlist queue
            if (library.size() > 0) addToEndForUser(state, library.get(0));
            if (library.size() > 1) addToEndForUser(state, library.get(1));
            if (library.size() > 2) addToEndForUser(state, library.get(2));
            return state;
        });
    }

    // --- Library Management Logic (Admin only) ---

    public List<Song> getLibrary() {
        return library;
    }

    public synchronized void addSongToLibrary(Song song) {
        if (song == null) return;
        // Generate simple ID if missing
        if (song.getId() == null || song.getId().trim().isEmpty()) {
            song.setId(UUID.randomUUID().toString());
        }
        library.add(song);
    }

    public synchronized void deleteSongFromLibrary(String songId) {
        if (songId == null) return;
        library.removeIf(s -> s.getId().equals(songId));
        // Also remove this song from all user playlist queues to prevent playback exceptions
        for (UserPlaylistState state : userStates.values()) {
            PlaylistNode temp = state.getHead();
            int index = 0;
            while (temp != null) {
                PlaylistNode nextNode = temp.next;
                if (temp.song.getId().equals(songId)) {
                    removeAtIndexForUser(state, index);
                    // Shifting indices due to deletion
                    index--;
                }
                temp = nextNode;
                index++;
            }
        }
    }

    // --- Private Linked List Algorithms ---

    private void recordHistoryForUser(UserPlaylistState state, Song song) {
        if (song == null) return;
        List<Song> history = state.getHistory();
        if (!history.isEmpty() && history.get(0).getId().equals(song.getId())) {
            return;
        }
        history.add(0, song);
        if (history.size() > 50) {
            history.remove(history.size() - 1);
        }
    }

    private void addToEndForUser(UserPlaylistState state, Song song) {
        PlaylistNode newNode = new PlaylistNode(song);
        if (state.getHead() == null) {
            state.setHead(newNode);
            state.setTail(newNode);
            state.setCurrent(newNode);
            recordHistoryForUser(state, newNode.song);
        } else {
            PlaylistNode tail = state.getTail();
            tail.next = newNode;
            newNode.prev = tail;
            state.setTail(newNode);
        }
    }

    private void playNextForUser(UserPlaylistState state, Song song) {
        PlaylistNode newNode = new PlaylistNode(song);
        if (state.getCurrent() == null) {
            state.setHead(newNode);
            state.setTail(newNode);
            state.setCurrent(newNode);
            recordHistoryForUser(state, newNode.song);
        } else {
            PlaylistNode current = state.getCurrent();
            PlaylistNode temp = current.next;
            current.next = newNode;
            newNode.prev = current;
            newNode.next = temp;
            if (temp != null) {
                temp.prev = newNode;
            } else {
                state.setTail(newNode);
            }
        }
    }

    private void nextForUser(UserPlaylistState state) {
        PlaylistNode current = state.getCurrent();
        if (current == null) return;
        
        if (current.next != null) {
            state.setCurrent(current.next);
            recordHistoryForUser(state, state.getCurrent().song);
        } else {
            if (state.getRepeatMode().equals("ALL")) {
                state.setCurrent(state.getHead());
                recordHistoryForUser(state, state.getCurrent().song);
            } else {
                state.setPlaying(false);
            }
        }
    }

    private void prevForUser(UserPlaylistState state) {
        PlaylistNode current = state.getCurrent();
        if (current == null) return;
        
        if (current.prev != null) {
            state.setCurrent(current.prev);
            recordHistoryForUser(state, state.getCurrent().song);
        } else {
            if (state.getRepeatMode().equals("ALL")) {
                state.setCurrent(state.getTail());
                recordHistoryForUser(state, state.getCurrent().song);
            } else {
                state.setCurrent(state.getHead());
                recordHistoryForUser(state, state.getCurrent().song);
            }
        }
    }

    private void selectSongForUser(UserPlaylistState state, String songId, int index) {
        PlaylistNode temp = state.getHead();
        int i = 0;
        while (temp != null) {
            if (i == index && temp.song.getId().equals(songId)) {
                state.setCurrent(temp);
                state.setPlaying(true);
                recordHistoryForUser(state, temp.song);
                return;
            }
            temp = temp.next;
            i++;
        }
        
        temp = state.getHead();
        while (temp != null) {
            if (temp.song.getId().equals(songId)) {
                state.setCurrent(temp);
                state.setPlaying(true);
                recordHistoryForUser(state, temp.song);
                return;
            }
            temp = temp.next;
        }
    }

    private void removeCurrentForUser(UserPlaylistState state) {
        PlaylistNode current = state.getCurrent();
        if (current == null) return;

        PlaylistNode toRemove = current;
        PlaylistNode newCurrent = null;

        if (toRemove.next != null) {
            newCurrent = toRemove.next;
        } else if (toRemove.prev != null) {
            newCurrent = toRemove.prev;
        }

        if (toRemove == state.getHead()) {
            state.setHead(toRemove.next);
        }
        if (toRemove == state.getTail()) {
            state.setTail(toRemove.prev);
        }
        if (toRemove.prev != null) {
            toRemove.prev.next = toRemove.next;
        }
        if (toRemove.next != null) {
            toRemove.next.prev = toRemove.prev;
        }

        state.setCurrent(newCurrent);
        if (newCurrent == null) {
            state.setPlaying(false);
        }
    }

    private void removeAtIndexForUser(UserPlaylistState state, int index) {
        PlaylistNode temp = state.getHead();
        int i = 0;
        while (temp != null) {
            if (i == index) {
                if (temp == state.getCurrent()) {
                    removeCurrentForUser(state);
                } else {
                    if (temp == state.getHead()) {
                        state.setHead(temp.next);
                    }
                    if (temp == state.getTail()) {
                        state.setTail(temp.prev);
                    }
                    if (temp.prev != null) {
                        temp.prev.next = temp.next;
                    }
                    if (temp.next != null) {
                        temp.next.prev = temp.prev;
                    }
                }
                return;
            }
            temp = temp.next;
            i++;
        }
    }

    private void reorderForUser(UserPlaylistState state, int fromIndex, int toIndex) {
        if (fromIndex == toIndex) return;

        PlaylistNode nodeToMove = state.getHead();
        int i = 0;
        while (nodeToMove != null && i < fromIndex) {
            nodeToMove = nodeToMove.next;
            i++;
        }

        if (nodeToMove == null) return;

        if (nodeToMove == state.getHead()) {
            state.setHead(nodeToMove.next);
        }
        if (nodeToMove == state.getTail()) {
            state.setTail(nodeToMove.prev);
        }
        if (nodeToMove.prev != null) {
            nodeToMove.prev.next = nodeToMove.next;
        }
        if (nodeToMove.next != null) {
            nodeToMove.next.prev = nodeToMove.prev;
        }

        nodeToMove.next = null;
        nodeToMove.prev = null;

        if (toIndex == 0) {
            if (state.getHead() == null) {
                state.setHead(nodeToMove);
                state.setTail(nodeToMove);
            } else {
                nodeToMove.next = state.getHead();
                state.getHead().prev = nodeToMove;
                state.setHead(nodeToMove);
            }
        } else {
            PlaylistNode targetNode = state.getHead();
            int j = 0;
            while (targetNode != null && j < toIndex) {
                if (targetNode.next == null) {
                    break;
                }
                targetNode = targetNode.next;
                j++;
            }

            if (targetNode == null) {
                state.setHead(nodeToMove);
                state.setTail(nodeToMove);
            } else if (j == toIndex) {
                PlaylistNode prevNode = targetNode.prev;
                nodeToMove.next = targetNode;
                nodeToMove.prev = prevNode;
                targetNode.prev = nodeToMove;
                if (prevNode != null) {
                    prevNode.next = nodeToMove;
                } else {
                    state.setHead(nodeToMove);
                }
            } else {
                nodeToMove.prev = targetNode;
                targetNode.next = nodeToMove;
                state.setTail(nodeToMove);
            }
        }
    }

    private Map<String, Object> getPlaylistStateForUser(UserPlaylistState state) {
        List<Song> queue = new ArrayList<>();
        PlaylistNode temp = state.getHead();
        int activeIndex = -1;
        int i = 0;
        
        while (temp != null) {
            queue.add(temp.song);
            if (temp == state.getCurrent()) {
                activeIndex = i;
            }
            temp = temp.next;
            i++;
        }

        Map<String, Object> stateMap = new HashMap<>();
        stateMap.put("queue", queue);
        stateMap.put("currentSong", state.getCurrent() != null ? state.getCurrent().song : null);
        stateMap.put("currentIndex", activeIndex);
        stateMap.put("repeatMode", state.getRepeatMode());
        stateMap.put("isPlaying", state.isPlaying());
        return stateMap;
    }

    // --- State-Specific Overloads (Delegates) ---

    public synchronized void addToEnd(String username, Song song) {
        addToEndForUser(getOrCreateState(username), song);
    }

    public synchronized void playNext(String username, Song song) {
        playNextForUser(getOrCreateState(username), song);
    }

    public synchronized void next(String username) {
        nextForUser(getOrCreateState(username));
    }

    public synchronized void prev(String username) {
        prevForUser(getOrCreateState(username));
    }

    public synchronized void selectSong(String username, String songId, int index) {
        selectSongForUser(getOrCreateState(username), songId, index);
    }

    public synchronized void removeCurrent(String username) {
        removeCurrentForUser(getOrCreateState(username));
    }

    public synchronized void removeAtIndex(String username, int index) {
        removeAtIndexForUser(getOrCreateState(username), index);
    }

    public synchronized void reorder(String username, int fromIndex, int toIndex) {
        reorderForUser(getOrCreateState(username), fromIndex, toIndex);
    }

    public synchronized Map<String, Object> getPlaylistState(String username) {
        return getPlaylistStateForUser(getOrCreateState(username));
    }

    public synchronized List<Song> getHistory(String username) {
        return new ArrayList<>(getOrCreateState(username).getHistory());
    }

    public synchronized void setPlaying(String username, boolean playing) {
        getOrCreateState(username).setPlaying(playing);
    }

    public synchronized void setRepeatMode(String username, String repeatMode) {
        if (repeatMode.equals("NONE") || repeatMode.equals("ONE") || repeatMode.equals("ALL")) {
            getOrCreateState(username).setRepeatMode(repeatMode);
        }
    }

    public synchronized void clear(String username) {
        UserPlaylistState state = getOrCreateState(username);
        state.setHead(null);
        state.setTail(null);
        state.setCurrent(null);
        state.setPlaying(false);
        state.getHistory().clear();
    }

    // --- Backward Compatible Signatures (For existing JUnit Tests) ---

    public synchronized void addToEnd(Song song) {
        addToEnd("default_user", song);
    }

    public synchronized void playNext(Song song) {
        playNext("default_user", song);
    }

    public synchronized void next() {
        next("default_user");
    }

    public synchronized void prev() {
        prev("default_user");
    }

    public synchronized void selectSong(String songId, int index) {
        selectSong("default_user", songId, index);
    }

    public synchronized void removeCurrent() {
        removeCurrent("default_user");
    }

    public synchronized void removeAtIndex(int index) {
        removeAtIndex("default_user", index);
    }

    public synchronized void reorder(int fromIndex, int toIndex) {
        reorder("default_user", fromIndex, toIndex);
    }

    public synchronized Map<String, Object> getPlaylistState() {
        return getPlaylistState("default_user");
    }

    public synchronized List<Song> getHistory() {
        return getHistory("default_user");
    }

    public synchronized void setPlaying(boolean playing) {
        setPlaying("default_user", playing);
    }

    public synchronized void setRepeatMode(String repeatMode) {
        setRepeatMode("default_user", repeatMode);
    }

    public synchronized void clear() {
        clear("default_user");
    }
}
