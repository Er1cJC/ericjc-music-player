<script setup lang="ts">
/**
 * 底部播放条（主界面与歌词详情页共用）。
 * 注意：<audio> 元素由父组件 App 持有（全站共享 currentTime/播放事件），
 * 本组件只负责控件 UI，进度与音量通过 v-model + seek 事件上抛。
 *
 * 音频设置区：音质档位（192K / 无损）、K歌模式开关、人声推子。
 */
import { Mic, Pause, Play, SkipBack, SkipForward, Volume2 } from '@lucide/vue';
import type { Song } from '../types';

const props = withDefaults(defineProps<{
  song: Song;
  isPlaying: boolean;
  currentTime: string;
  durationTime: string;
  progress: number;
  volume: number;
  variant?: 'main' | 'detail';
  quality: 'standard' | 'lossless';
  /** 当前歌曲是否提供真正的无损档（无损源才生成 FLAC） */
  losslessAvailable: boolean;
  karaokeEnabled: boolean;
  karaokeAvailable: boolean;
  vocalVolume: number;
}>(), {
  variant: 'main'
});

const emit = defineEmits<{
  'update:progress': [value: number];
  'update:volume': [value: number];
  'update:quality': [value: 'standard' | 'lossless'];
  'update:vocalVolume': [value: number];
  seek: [value: number];
  'toggle-playback': [];
  'toggle-karaoke': [];
  previous: [];
  next: [];
  'open-detail': [];
  'search-field': [field: 'title' | 'artist' | 'album', value: string];
}>();

function onProgressInput(event: Event) {
  const value = Number((event.target as HTMLInputElement).value);
  emit('update:progress', value);
  emit('seek', value);
}

function onVolumeInput(event: Event) {
  emit('update:volume', Number((event.target as HTMLInputElement).value));
}

function onVocalInput(event: Event) {
  emit('update:vocalVolume', Number((event.target as HTMLInputElement).value));
}

function handleMetadataKeydown(event: KeyboardEvent, field: 'title' | 'artist' | 'album', value: string) {
  if (event.key === 'Enter' || event.key === ' ') {
    event.preventDefault();
    event.stopPropagation();
    emit('search-field', field, value);
  }
}

function markCoverLoaded(e: Event) {
  const img = e.target;
  if (img instanceof HTMLImageElement) { img.style.display = ''; img.parentElement?.classList.add('has-image'); }
}
function hideBrokenImage(e: Event) {
  const img = e.target;
  if (img instanceof HTMLImageElement) { img.style.display = 'none'; img.parentElement?.classList.remove('has-image'); }
}
</script>

<template>
  <footer class="player-bar" :class="{ 'detail-player-bar': variant === 'detail' }">
    <div class="mini-track" @click="variant === 'main' ? emit('open-detail') : undefined">
      <div class="cover-small" :style="{ background: song.color }">
        <img :src="song.coverUrl" :alt="`${song.title} 封面`" @load="markCoverLoaded" @error="hideBrokenImage" />
        <span>{{ song.cover }}</span>
      </div>
      <div>
        <strong>{{ song.title }}</strong>
        <small>
          <span class="metadata-link" role="button" tabindex="0" @click.stop="emit('search-field', 'artist', song.artist)" @keydown="handleMetadataKeydown($event, 'artist', song.artist)">{{ song.artist }}</span>
          <span aria-hidden="true"> · </span>
          <span class="metadata-link" role="button" tabindex="0" @click.stop="emit('search-field', 'album', song.album)" @keydown="handleMetadataKeydown($event, 'album', song.album)">{{ song.album }}</span>
        </small>
      </div>
    </div>
    <div class="transport">
      <div class="transport-buttons">
        <button class="icon-button" type="button" aria-label="上一首" @click="emit('previous')"><SkipBack :size="20" /></button>
        <button class="play-button" type="button" aria-label="播放或暂停" @click="emit('toggle-playback')"><Pause v-if="isPlaying" :size="22" /><Play v-else :size="22" /></button>
        <button class="icon-button" type="button" aria-label="下一首" @click="emit('next')"><SkipForward :size="20" /></button>
      </div>
      <div class="progress-line">
        <span>{{ currentTime }}</span>
        <input :value="progress" type="range" min="0" max="100" step="0.1" @input="onProgressInput" />
        <span>{{ durationTime }}</span>
      </div>
    </div>
    <div class="player-right">
      <div class="volume-box">
        <Volume2 :size="20" />
        <input :value="volume" type="range" min="0" max="100" aria-label="音量" @input="onVolumeInput" />
      </div>
      <div class="audio-extras">
        <div class="quality-switch" role="group" aria-label="音质选择">
          <button type="button" :class="{ active: quality === 'standard' }" title="标准音质 192kbps MP3" @click="emit('update:quality', 'standard')">192K</button>
          <button
            type="button"
            :class="{ active: quality === 'lossless' }"
            :disabled="!losslessAvailable"
            :title="losslessAvailable ? '无损音质 FLAC' : '该歌曲没有无损版本（音源本身为有损格式）'"
            @click="emit('update:quality', 'lossless')"
          >无损</button>
        </div>
        <button
          class="karaoke-toggle"
          type="button"
          :class="{ active: karaokeEnabled && karaokeAvailable }"
          :disabled="!karaokeAvailable"
          :title="karaokeAvailable ? (karaokeEnabled ? '关闭 K歌模式' : '开启 K歌模式：人声与伴奏分离播放') : '该歌曲暂未生成 K歌 版本'"
          @click="emit('toggle-karaoke')"
        >
          <Mic :size="15" />K歌
        </button>
        <label v-if="karaokeEnabled && karaokeAvailable" class="vocal-slider" title="人声音量：0% 为纯伴奏，100% 为原曲">
          <span>人声</span>
          <input :value="vocalVolume" type="range" min="0" max="100" aria-label="人声音量" @input="onVocalInput" />
          <span class="vocal-value">{{ vocalVolume }}%</span>
        </label>
      </div>
    </div>
  </footer>
</template>
