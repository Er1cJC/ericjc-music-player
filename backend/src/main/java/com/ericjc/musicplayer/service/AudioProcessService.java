package com.ericjc.musicplayer.service;

import com.ericjc.musicplayer.entity.Song;
import com.ericjc.musicplayer.repository.SongRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * 音频处理服务：为歌曲生成两档音质（192kbps MP3 / FLAC），
 * 并通过 pymss（Mel-Band RoFormer 卡拉OK模型）离线分离人声与伴奏供 K 歌模式使用。
 *
 * <p>所有任务在单线程队列中串行执行：GPU 推理不能并发，转码也避免同时抢占 CPU。
 * 批量处理时先把多首歌的音频硬链接到临时目录，一次进程加载模型处理一批，
 * 避免「每首歌都重新加载 1.6GB 模型」带来的巨大开销。</p>
 */
@Service
public class AudioProcessService {

    private static final Logger log = LoggerFactory.getLogger(AudioProcessService.class);

    public static final String KARAOKE_NONE = "NONE";
    public static final String KARAOKE_PENDING = "PENDING";
    public static final String KARAOKE_PROCESSING = "PROCESSING";
    public static final String KARAOKE_READY = "READY";
    public static final String KARAOKE_FAILED = "FAILED";

    /** 单批分离的歌曲数：太小则模型加载次数多，太大则单次任务过长、失败重试代价高。 */
    private static final int KARAOKE_BATCH_SIZE = 8;

    private final SongRepository songRepository;
    private final Path uploadPath;
    private final String ffmpegBin;
    private final String pymssPython;
    private final String pymssModelDir;
    private final String pymssModel;
    private final String mp3Bitrate;
    private final Path separateScript;

    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "audio-process");
        thread.setDaemon(true);
        return thread;
    });

    /** 批量处理进度（单线程串行，volatile 字段保证可见性）。 */
    private volatile BatchState batch;

    public AudioProcessService(SongRepository songRepository,
                               @Value("${app.upload-dir:uploads}") String uploadDir,
                               @Value("${app.audio.ffmpeg:ffmpeg}") String ffmpegBin,
                               @Value("${app.audio.pymss-python:}") String pymssPython,
                               @Value("${app.audio.pymss-model-dir:}") String pymssModelDir,
                               @Value("${app.audio.pymss-model:mel_band_roformer_karaoke_becruily}") String pymssModel,
                               @Value("${app.audio.mp3-bitrate:192k}") String mp3Bitrate) {
        this.songRepository = songRepository;
        this.uploadPath = Path.of(uploadDir).toAbsolutePath().normalize();
        this.ffmpegBin = ffmpegBin;
        this.pymssPython = pymssPython;
        this.pymssModelDir = pymssModelDir;
        this.pymssModel = pymssModel;
        this.mp3Bitrate = mp3Bitrate;
        this.separateScript = Path.of("scripts", "pymss_separate.py").toAbsolutePath().normalize();
    }

    /** 提交单曲处理（上传/编辑时触发，幂等：已生成的档位会跳过）。 */
    public void submit(Long songId) {
        executor.submit(() -> {
            try {
                processSong(songId);
            } catch (Exception e) {
                log.warn("歌曲 {} 音频处理失败: {}", songId, e.getMessage());
            }
        });
    }

    /** 启动全库批量处理（补齐音质档位 + 生成 K 歌轨），返回初始进度。 */
    public synchronized Map<String, Object> startBatch() {
        if (batch != null && batch.running) {
            return status();
        }
        List<Long> ids = new ArrayList<>();
        for (Song song : songRepository.findAll()) {
            ids.add(song.getId());
        }
        BatchState state = new BatchState(ids.size());
        batch = state;
        executor.submit(() -> {
            state.running = true;
            try {
                // 阶段 1：逐首补齐两档音质（ffmpeg 很快），并收集仍需分离 K 歌轨的歌曲
                List<Long> needKaraoke = new ArrayList<>();
                for (Long id : ids) {
                    Song song = songRepository.findById(id).orElse(null);
                    if (song == null) {
                        state.failed++;
                        continue;
                    }
                    state.currentTitle = song.getTitle();
                    try {
                        transcodeIfNeeded(song);
                        if (song.getVocalsUrl() == null || song.getInstrumentalUrl() == null) {
                            needKaraoke.add(id);
                        }
                        state.done++;
                    } catch (Exception e) {
                        state.failed++;
                        log.warn("歌曲 {} 转码失败: {}", id, e.getMessage());
                    }
                }

                // 阶段 2：分批分离（每批一次进程，模型只加载一次）
                for (int start = 0; start < needKaraoke.size(); start += KARAOKE_BATCH_SIZE) {
                    int end = Math.min(start + KARAOKE_BATCH_SIZE, needKaraoke.size());
                    List<Song> chunk = new ArrayList<>();
                    for (Long id : needKaraoke.subList(start, end)) {
                        songRepository.findById(id).ifPresent(chunk::add);
                    }
                    if (chunk.isEmpty()) {
                        continue;
                    }
                    state.currentTitle = "K歌分离 " + (start + 1) + "-" + end + " / " + needKaraoke.size();
                    try {
                        separateBatch(chunk);
                    } catch (Exception e) {
                        log.warn("批量分离失败（{}-{}）: {}", start + 1, end, e.getMessage());
                        for (Song song : chunk) {
                            song.setKaraokeStatus(KARAOKE_FAILED);
                            songRepository.save(song);
                        }
                    }
                }
            } finally {
                state.running = false;
                state.currentTitle = "";
            }
        });
        return status();
    }

    /** 当前批量进度。 */
    public synchronized Map<String, Object> status() {
        Map<String, Object> result = new LinkedHashMap<>();
        BatchState state = batch;
        if (state == null) {
            result.put("running", false);
            result.put("total", 0);
            result.put("done", 0);
            result.put("failed", 0);
            result.put("currentTitle", "");
            result.put("karaokeReadyCount", songRepository.countKaraokeReady());
            result.put("losslessCount", songRepository.countLosslessReady());
            result.put("totalSongs", songRepository.count());
            return result;
        }
        result.put("running", state.running);
        result.put("total", state.total);
        result.put("done", state.done);
        result.put("failed", state.failed);
        result.put("currentTitle", state.currentTitle);
        result.put("karaokeReadyCount", songRepository.countKaraokeReady());
        result.put("losslessCount", songRepository.countLosslessReady());
        result.put("totalSongs", songRepository.count());
        return result;
    }

    /** 单曲处理：转码缺失档位 + 分离 K 歌轨（上传/编辑时使用）。 */
    void processSong(Long songId) {
        Song song = songRepository.findById(songId).orElse(null);
        if (song == null) {
            return;
        }
        transcodeIfNeeded(song);
        if (song.getVocalsUrl() != null && song.getInstrumentalUrl() != null) {
            return;
        }
        List<Song> single = new ArrayList<>();
        single.add(song);
        try {
            separateBatch(single);
        } catch (Exception e) {
            song.setKaraokeStatus(KARAOKE_FAILED);
            songRepository.save(song);
            log.warn("歌曲 {} K歌分离失败: {}", songId, e.getMessage());
        }
    }

    /** 转码缺失的 192k MP3 / FLAC 档位（已存在的跳过）。
     *  FLAC 只有无损源才生成：有损源（MP3/AAC 等）转 FLAC 属于假无损，文件变大而音质不变，
     *  因此对有损源不生成 FLAC 档，前端也就不会显示“无损”选项。 */
    private void transcodeIfNeeded(Song song) {
        Path source = resolveUploadedFile(song.getAudioUrl());
        if (source == null || !Files.isRegularFile(source)) {
            log.warn("歌曲 {} 的原始音频不存在: {}", song.getId(), song.getAudioUrl());
            return;
        }
        Path audioDir = uploadPath.resolve("audio");
        String base = UUID.randomUUID().toString();
        try {
            Files.createDirectories(audioDir);
        } catch (IOException e) {
            log.warn("创建音频目录失败: {}", e.getMessage());
            return;
        }

        if (song.getAudioUrlMp3() == null) {
            try {
                Path mp3 = audioDir.resolve(base + ".mp3");
                runFfmpeg(source, mp3, "-b:a", mp3Bitrate, "-codec:a", "libmp3lame");
                song.setAudioUrlMp3("/uploads/audio/" + mp3.getFileName());
                songRepository.save(song);
            } catch (Exception e) {
                log.warn("歌曲 {} 转 192k MP3 失败: {}", song.getId(), e.getMessage());
            }
        }

        if (isLosslessSource(source)) {
            if (song.getAudioUrlFlac() == null) {
                try {
                    Path flac = audioDir.resolve(base + ".flac");
                    runFfmpeg(source, flac, "-codec:a", "flac");
                    song.setAudioUrlFlac("/uploads/audio/" + flac.getFileName());
                    songRepository.save(song);
                } catch (Exception e) {
                    log.warn("歌曲 {} 转 FLAC 失败: {}", song.getId(), e.getMessage());
                }
            }
        } else if (song.getAudioUrlFlac() != null) {
            // 历史数据里可能已生成过假无损（有损源转 FLAC）：清理掉，避免误导用户
            Path staleFlac = resolveUploadedFile(song.getAudioUrlFlac());
            if (staleFlac != null) {
                try {
                    Files.deleteIfExists(staleFlac);
                } catch (IOException ignored) {
                }
            }
            song.setAudioUrlFlac(null);
            songRepository.save(song);
            log.info("歌曲 {} 源为有损格式，已移除 FLAC 档位", song.getId());
        }
    }

    /** 是否无损源格式：只有这些源才值得生成 FLAC 档位。 */
    private static boolean isLosslessSource(Path source) {
        String name = source.getFileName().toString().toLowerCase();
        return name.endsWith(".flac") || name.endsWith(".wav") || name.endsWith(".ape")
                || name.endsWith(".alac") || name.endsWith(".aiff") || name.endsWith(".aif")
                || name.endsWith(".wv") || name.endsWith(".dsf") || name.endsWith(".dff");
    }

    /**
     * 批量分离一组歌曲：把音频硬链接进临时目录，一次 pymss 进程处理整批，
     * 再把输出按约定文件名回填给对应歌曲。模型加载开销只付一次。
     */
    private void separateBatch(List<Song> songs) throws Exception {
        if (songs.isEmpty()) {
            return;
        }
        if (pymssPython == null || pymssPython.isBlank() || !Files.isRegularFile(Path.of(pymssPython))) {
            log.warn("未配置 pymss 运行环境，跳过 K歌分离");
            return;
        }
        if (!Files.isRegularFile(separateScript)) {
            throw new IOException("缺少分离脚本: " + separateScript);
        }

        Path batchRoot = uploadPath.resolve(".karaoke-batch");
        deleteRecursively(batchRoot);
        Path inputDir = batchRoot.resolve("in");
        Path outputDir = batchRoot.resolve("out");
        Files.createDirectories(inputDir);
        Files.createDirectories(outputDir);

        Map<String, Song> byStem = new LinkedHashMap<>();
        for (Song song : songs) {
            Path source = resolveUploadedFile(song.getAudioUrl());
            if (source == null || !Files.isRegularFile(source)) {
                song.setKaraokeStatus(KARAOKE_FAILED);
                songRepository.save(song);
                continue;
            }
            String fileName = source.getFileName().toString();
            int dot = fileName.lastIndexOf('.');
            String ext = dot > 0 ? fileName.substring(dot) : ".mp3";
            String stem = "s" + song.getId();
            Path link = inputDir.resolve(stem + ext);
            try {
                Files.createLink(link, source);
            } catch (Exception e) {
                Files.copy(source, link, StandardCopyOption.REPLACE_EXISTING);
            }
            byStem.put(stem, song);
            song.setKaraokeStatus(KARAOKE_PROCESSING);
            songRepository.save(song);
        }
        if (byStem.isEmpty()) {
            deleteRecursively(batchRoot);
            return;
        }

        List<String> cmd = List.of(
                pymssPython,
                separateScript.toString(),
                pymssModel,
                pymssModelDir,
                inputDir.toString(),
                outputDir.toString(),
                mp3Bitrate
        );
        ProcessBuilder builder = new ProcessBuilder(cmd);
        builder.redirectErrorStream(true);
        Process process = builder.start();
        String output;
        try (var stream = process.getInputStream()) {
            output = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
        boolean finished = process.waitFor(60, TimeUnit.MINUTES);
        if (!finished) {
            process.destroyForcibly();
            deleteRecursively(batchRoot);
            throw new IOException("批量分离超时（60 分钟）");
        }
        if (process.exitValue() != 0) {
            deleteRecursively(batchRoot);
            throw new IOException("分离进程退出码 " + process.exitValue() + ": " + tail(output));
        }

        Path karaokeDir = uploadPath.resolve("karaoke");
        Files.createDirectories(karaokeDir);
        for (Map.Entry<String, Song> entry : byStem.entrySet()) {
            String stem = entry.getKey();
            Song song = entry.getValue();
            Path vocalsSrc = outputDir.resolve(stem + "_Vocals.mp3");
            Path instrumentalSrc = outputDir.resolve(stem + "_Instrumental.mp3");
            if (!Files.isRegularFile(vocalsSrc) || !Files.isRegularFile(instrumentalSrc)) {
                song.setKaraokeStatus(KARAOKE_FAILED);
                songRepository.save(song);
                log.warn("歌曲 {} 分离输出缺失", song.getId());
                continue;
            }
            String id = UUID.randomUUID().toString();
            Path vocalsDest = karaokeDir.resolve(id + "_vocals.mp3");
            Path instrumentalDest = karaokeDir.resolve(id + "_instrumental.mp3");
            Files.copy(vocalsSrc, vocalsDest, StandardCopyOption.REPLACE_EXISTING);
            Files.copy(instrumentalSrc, instrumentalDest, StandardCopyOption.REPLACE_EXISTING);
            song.setVocalsUrl("/uploads/karaoke/" + vocalsDest.getFileName());
            song.setInstrumentalUrl("/uploads/karaoke/" + instrumentalDest.getFileName());
            song.setKaraokeStatus(KARAOKE_READY);
            songRepository.save(song);
            log.info("歌曲 {} K歌轨生成完成", song.getId());
        }
        deleteRecursively(batchRoot);
    }

    private void runFfmpeg(Path source, Path target, String... extraArgs) throws Exception {
        List<String> cmd = new ArrayList<>();
        cmd.add(ffmpegBin);
        cmd.add("-y");
        cmd.add("-i");
        cmd.add(source.toString());
        cmd.add("-vn");
        cmd.addAll(List.of(extraArgs));
        cmd.add(target.toString());
        ProcessBuilder builder = new ProcessBuilder(cmd);
        builder.redirectErrorStream(true);
        Process process = builder.start();
        String output;
        try (var stream = process.getInputStream()) {
            output = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
        boolean finished = process.waitFor(5, TimeUnit.MINUTES);
        if (!finished) {
            process.destroyForcibly();
            throw new IOException("转码超时（5 分钟）");
        }
        if (process.exitValue() != 0) {
            throw new IOException("转码失败: " + tail(output));
        }
    }

    private Path resolveUploadedFile(String url) {
        if (url == null || !url.startsWith("/uploads/")) {
            return null;
        }
        try {
            String relative = java.net.URLDecoder.decode(url.substring("/uploads/".length()), StandardCharsets.UTF_8);
            Path path = uploadPath.resolve(relative).normalize();
            return path.startsWith(uploadPath) ? path : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static void deleteRecursively(Path root) {
        if (!Files.exists(root)) {
            return;
        }
        try (var walk = Files.walk(root)) {
            walk.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                }
            });
        } catch (IOException ignored) {
        }
    }

    private static String tail(String text) {
        if (text == null) {
            return "";
        }
        String trimmed = text.strip();
        return trimmed.length() <= 400 ? trimmed : trimmed.substring(trimmed.length() - 400);
    }

    private static final class BatchState {
        volatile boolean running;
        final int total;
        volatile int done;
        volatile int failed;
        volatile String currentTitle = "";

        BatchState(int total) {
            this.total = total;
        }
    }
}
