package com.ericjc.musicplayer.controller;

import com.ericjc.musicplayer.entity.Song;
import com.ericjc.musicplayer.repository.SongRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 专辑维度接口。
 *
 * <p>封面按专辑名复用：同一专辑的歌曲共用一张封面，上传新歌时前端据此自动套用已有封面，
 * 用户无需为同专辑每首歌重复上传图片。</p>
 */
@RestController
@RequestMapping("/api/albums")
public class AlbumController {

    private final SongRepository songRepository;

    public AlbumController(SongRepository songRepository) {
        this.songRepository = songRepository;
    }

    /** 返回所有专辑及其代表性封面（取该专辑第一首有封面的歌）。 */
    @GetMapping
    public List<Map<String, Object>> listAlbums() {
        Map<String, Map<String, Object>> byAlbum = new LinkedHashMap<>();
        for (Song song : songRepository.findAll()) {
            String album = song.getAlbum();
            if (album == null || album.isBlank()) {
                continue;
            }
            Map<String, Object> entry = byAlbum.get(album);
            if (entry == null) {
                entry = new LinkedHashMap<>();
                entry.put("album", album);
                entry.put("coverUrl", null);
                entry.put("songCount", 0);
                byAlbum.put(album, entry);
            }
            if (entry.get("coverUrl") == null && song.getCoverUrl() != null && !song.getCoverUrl().isBlank()) {
                entry.put("coverUrl", song.getCoverUrl());
            }
            entry.put("songCount", (int) entry.get("songCount") + 1);
        }
        return new ArrayList<>(byAlbum.values());
    }
}
