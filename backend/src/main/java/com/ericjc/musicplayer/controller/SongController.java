package com.ericjc.musicplayer.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ericjc.musicplayer.dto.SongDto;
import com.ericjc.musicplayer.entity.User;
import com.ericjc.musicplayer.service.SongService;

@RestController
@RequestMapping("/api/songs")
public class SongController {

    private final SongService songService;

    public SongController(SongService songService) {
        this.songService = songService;
    }

    @GetMapping
    public List<SongDto> listSongs(@AuthenticationPrincipal User user) {
        return songService.getAllSongs(user);
    }

    //“这个方法处理 /api/songs 的 GET 请求。Spring Security 会通过 @AuthenticationPrincipal 自动将
    //当前 JWT 令牌解析出的用户信息注入为入参；随后 Controller 调用 Service 层的 getAllSongs 获取附
    //带该用户收藏状态的歌曲传输对象（SongDto）列表，最终由框架自动序列化为 JSON 数组响应给前端。”
    //
}
