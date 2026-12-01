package com.ericjc.musicplayer.repository;

import com.ericjc.musicplayer.entity.Song;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface SongRepository extends JpaRepository<Song, Long> {

    /** K 歌人声与伴奏都已生成的歌曲数。 */
    @Query("SELECT COUNT(s) FROM Song s WHERE s.vocalsUrl IS NOT NULL AND s.instrumentalUrl IS NOT NULL")
    long countKaraokeReady();

    /** 无损音质档已生成的歌曲数。 */
    @Query("SELECT COUNT(s) FROM Song s WHERE s.audioUrlFlac IS NOT NULL")
    long countLosslessReady();

    /** 取该专辑已有的一首歌（用于复用专辑封面）。 */
    Optional<Song> findFirstByAlbumAndCoverUrlIsNotNullOrderByIdAsc(String album);
}
