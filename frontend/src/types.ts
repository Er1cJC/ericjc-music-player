/**
 * 全局共享类型。
 */

export type Song = {
  id: number;
  title: string;
  artist: string;
  album: string;
  duration: number;
  coverUrl: string;
  audioUrl: string;
  lyricUrl: string | null;
  /** 192kbps 标准音质档（缺省时回退 audioUrl） */
  audioUrlMp3?: string | null;
  /** 无损音质档（缺省时回退 audioUrl） */
  audioUrlFlac?: string | null;
  /** K歌人声轨 */
  vocalsUrl?: string | null;
  /** K歌伴奏轨 */
  instrumentalUrl?: string | null;
  /** K歌分离状态：NONE / PENDING / PROCESSING / READY / FAILED */
  karaokeStatus?: string | null;
  /** 封面缺失时的首字母占位文本 */
  cover: string;
  /** 封面底色（按歌曲 id 派生） */
  color: string;
};

export type SongResponse = {
  id: number;
  title: string;
  artist: string;
  album: string;
  duration: number;
  coverUrl: string;
  audioUrl: string;
  lyricUrl: string | null;
  liked: boolean;
  audioUrlMp3?: string | null;
  audioUrlFlac?: string | null;
  vocalsUrl?: string | null;
  instrumentalUrl?: string | null;
  karaokeStatus?: string | null;
};

export type ViewKey = 'discover' | 'search' | 'library' | 'playlist' | 'admin' | 'profile';

export type AdminSortKey = 'imported' | 'title' | 'artist' | 'album';

export type PlaylistSummary = { id: number; name: string; description: string | null; songCount: number; createdAt: string };
export type PlaylistDetail = { id: number; name: string; description: string | null; songs: Song[] };
export type PlaylistDetailResponse = Omit<PlaylistDetail, 'songs'> & { songs: SongResponse[] };

export type AuthUser = { userId: number; username: string; role: string; nickname: string | null; avatarUrl: string | null; bio: string | null };

export type AdminUser = { id: number; username: string; role: string; createdAt: string };

/** 专辑维度信息：封面按专辑名复用 */
export type AlbumSummary = { album: string; coverUrl: string | null; songCount: number };

export type BatchSongItem = {
  file: File;
  title: string;
  artist: string;
  album: string;
  duration: number;
  cover: File | null;
  coverPreview: string;
  metadataMessage: string;
  status: 'pending' | 'uploading' | 'done' | 'failed';
  error: string;
};
