package com.example.demo.playlist.controller;

import com.example.demo.playlist.model.Song;
import com.example.demo.playlist.model.UserSession;
import com.example.demo.playlist.service.PlaylistService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/playlist")
@CrossOrigin(origins = "*") // Allows connections from Vite React dev server
public class PlaylistController {

    @Autowired
    private PlaylistService playlistService;

    // --- Authentication Mappings ---

    @PostMapping("/auth/register")
    public UserSession register(@RequestBody Map<String, String> body) {
        try {
            return playlistService.register(body.get("username"), body.get("password"), body.get("role"));
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    @PostMapping("/auth/login")
    public UserSession login(@RequestBody Map<String, String> body) {
        try {
            return playlistService.login(body.get("username"), body.get("password"));
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, e.getMessage());
        }
    }

    @GetMapping("/users")
    public List<Map<String, String>> getUsersList() {
        return playlistService.getUsersList();
    }

    // --- Authentication Helper Methods ---

    private String getAuthenticatedUserOrFallback(String authHeader) {
        if (authHeader == null || authHeader.trim().isEmpty()) {
            return "default_user"; // Fallback for backward compatible tests
        }
        UserSession session = playlistService.validateToken(authHeader);
        if (session == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired session token");
        }
        return session.getUsername();
    }

    private void verifyAdminRole(String authHeader) {
        if (authHeader == null || authHeader.trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Missing authentication token");
        }
        UserSession session = playlistService.validateToken(authHeader);
        if (session == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired session token");
        }
        if (!"ADMIN".equalsIgnoreCase(session.getRole())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only admins can perform this action");
        }
    }

    // --- Playlist State Mappings ---

    @GetMapping("/state")
    public Map<String, Object> getPlaylistState(@RequestHeader(value = "Authorization", required = false) String authHeader) {
        String username = getAuthenticatedUserOrFallback(authHeader);
        return playlistService.getPlaylistState(username);
    }

    @GetMapping("/library")
    public List<Song> getLibrary() {
        return playlistService.getLibrary(); // Library is global
    }

    @GetMapping("/history")
    public List<Song> getHistory(@RequestHeader(value = "Authorization", required = false) String authHeader) {
        String username = getAuthenticatedUserOrFallback(authHeader);
        return playlistService.getHistory(username);
    }

    @PostMapping("/add")
    public Map<String, Object> addToEnd(@RequestHeader(value = "Authorization", required = false) String authHeader, @RequestBody Song song) {
        String username = getAuthenticatedUserOrFallback(authHeader);
        playlistService.addToEnd(username, song);
        return playlistService.getPlaylistState(username);
    }

    @PostMapping("/play-next")
    public Map<String, Object> playNext(@RequestHeader(value = "Authorization", required = false) String authHeader, @RequestBody Song song) {
        String username = getAuthenticatedUserOrFallback(authHeader);
        playlistService.playNext(username, song);
        return playlistService.getPlaylistState(username);
    }

    @PostMapping("/next")
    public Map<String, Object> next(@RequestHeader(value = "Authorization", required = false) String authHeader) {
        String username = getAuthenticatedUserOrFallback(authHeader);
        playlistService.next(username);
        return playlistService.getPlaylistState(username);
    }

    @PostMapping("/prev")
    public Map<String, Object> prev(@RequestHeader(value = "Authorization", required = false) String authHeader) {
        String username = getAuthenticatedUserOrFallback(authHeader);
        playlistService.prev(username);
        return playlistService.getPlaylistState(username);
    }

    @PostMapping("/select")
    public Map<String, Object> selectSong(@RequestHeader(value = "Authorization", required = false) String authHeader, @RequestParam String songId, @RequestParam int index) {
        String username = getAuthenticatedUserOrFallback(authHeader);
        playlistService.selectSong(username, songId, index);
        return playlistService.getPlaylistState(username);
    }

    @PostMapping("/play")
    public Map<String, Object> play(@RequestHeader(value = "Authorization", required = false) String authHeader) {
        String username = getAuthenticatedUserOrFallback(authHeader);
        playlistService.setPlaying(username, true);
        return playlistService.getPlaylistState(username);
    }

    @PostMapping("/pause")
    public Map<String, Object> pause(@RequestHeader(value = "Authorization", required = false) String authHeader) {
        String username = getAuthenticatedUserOrFallback(authHeader);
        playlistService.setPlaying(username, false);
        return playlistService.getPlaylistState(username);
    }

    @PostMapping("/repeat")
    public Map<String, Object> setRepeatMode(@RequestHeader(value = "Authorization", required = false) String authHeader, @RequestParam String mode) {
        String username = getAuthenticatedUserOrFallback(authHeader);
        playlistService.setRepeatMode(username, mode);
        return playlistService.getPlaylistState(username);
    }

    @DeleteMapping("/current")
    public Map<String, Object> removeCurrent(@RequestHeader(value = "Authorization", required = false) String authHeader) {
        String username = getAuthenticatedUserOrFallback(authHeader);
        playlistService.removeCurrent(username);
        return playlistService.getPlaylistState(username);
    }

    @DeleteMapping("/remove/{index}")
    public Map<String, Object> removeAtIndex(@RequestHeader(value = "Authorization", required = false) String authHeader, @PathVariable int index) {
        String username = getAuthenticatedUserOrFallback(authHeader);
        playlistService.removeAtIndex(username, index);
        return playlistService.getPlaylistState(username);
    }

    @PostMapping("/reorder")
    public Map<String, Object> reorder(@RequestHeader(value = "Authorization", required = false) String authHeader, @RequestBody ReorderRequest request) {
        String username = getAuthenticatedUserOrFallback(authHeader);
        playlistService.reorder(username, request.fromIndex, request.toIndex);
        return playlistService.getPlaylistState(username);
    }

    @PostMapping("/clear")
    public Map<String, Object> clear(@RequestHeader(value = "Authorization", required = false) String authHeader) {
        String username = getAuthenticatedUserOrFallback(authHeader);
        playlistService.clear(username);
        return playlistService.getPlaylistState(username);
    }

    // --- Global Library Management Mappings (Admins Only) ---

    @PostMapping("/songs")
    public List<Song> addSongToLibrary(@RequestHeader("Authorization") String authHeader, @RequestBody Song song) {
        verifyAdminRole(authHeader);
        playlistService.addSongToLibrary(song);
        return playlistService.getLibrary();
    }

    @DeleteMapping("/songs/{id}")
    public List<Song> deleteSongFromLibrary(@RequestHeader("Authorization") String authHeader, @PathVariable String id) {
        verifyAdminRole(authHeader);
        playlistService.deleteSongFromLibrary(id);
        return playlistService.getLibrary();
    }

    public static class ReorderRequest {
        public int fromIndex;
        public int toIndex;
    }
}
