package com.ericjc.musicplayer.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "songs")
public class Song {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 200)
    private String artist;

    @Column(nullable = false, length = 200)
    private String album;

    @Column(nullable = false)
    private Integer duration;

    @Column(name = "cover_url", length = 500)
    private String coverUrl;

    @Column(name = "audio_url", nullable = false, length = 500)
    private String audioUrl;

    @Column(name = "lyric_url", length = 500)
    private String lyricUrl;

    /** 192kbps 标准音质档（MP3，由原音频转码生成） */
    @Column(name = "audio_url_mp3", length = 500)
    private String audioUrlMp3;

    /** 无损音质档（FLAC，由原音频转码生成） */
    @Column(name = "audio_url_flac", length = 500)
    private String audioUrlFlac;

    /** K歌人声轨（MP3，AI 分离生成） */
    @Column(name = "vocals_url", length = 500)
    private String vocalsUrl;

    /** K歌伴奏轨（MP3，AI 分离生成） */
    @Column(name = "instrumental_url", length = 500)
    private String instrumentalUrl;

    /** K歌分离状态：NONE / PENDING / PROCESSING / READY / FAILED */
    @Column(name = "karaoke_status", length = 20)
    private String karaokeStatus = "NONE";

    public Song() {}

    public Song(String title, String artist, String album, Integer duration,
                String coverUrl, String audioUrl, String lyricUrl) {
        this.title = title;
        this.artist = artist;
        this.album = album;
        this.duration = duration;
        this.coverUrl = coverUrl;
        this.audioUrl = audioUrl;
        this.lyricUrl = lyricUrl;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getArtist() { return artist; }
    public void setArtist(String artist) { this.artist = artist; }
    public String getAlbum() { return album; }
    public void setAlbum(String album) { this.album = album; }
    public Integer getDuration() { return duration; }
    public void setDuration(Integer duration) { this.duration = duration; }
    public String getCoverUrl() { return coverUrl; }
    public void setCoverUrl(String coverUrl) { this.coverUrl = coverUrl; }
    public String getAudioUrl() { return audioUrl; }
    public void setAudioUrl(String audioUrl) { this.audioUrl = audioUrl; }
    public String getLyricUrl() { return lyricUrl; }
    public void setLyricUrl(String lyricUrl) { this.lyricUrl = lyricUrl; }
    public String getAudioUrlMp3() { return audioUrlMp3; }
    public void setAudioUrlMp3(String audioUrlMp3) { this.audioUrlMp3 = audioUrlMp3; }
    public String getAudioUrlFlac() { return audioUrlFlac; }
    public void setAudioUrlFlac(String audioUrlFlac) { this.audioUrlFlac = audioUrlFlac; }
    public String getVocalsUrl() { return vocalsUrl; }
    public void setVocalsUrl(String vocalsUrl) { this.vocalsUrl = vocalsUrl; }
    public String getInstrumentalUrl() { return instrumentalUrl; }
    public void setInstrumentalUrl(String instrumentalUrl) { this.instrumentalUrl = instrumentalUrl; }
    public String getKaraokeStatus() { return karaokeStatus; }
    public void setKaraokeStatus(String karaokeStatus) { this.karaokeStatus = karaokeStatus; }
}
