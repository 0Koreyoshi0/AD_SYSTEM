package com.adput.video.auth;

import com.adput.common.api.ApiResult;
import com.adput.common.api.ErrorCode;
import com.adput.common.exception.BizException;
import com.adput.common.jwt.JwtCodec;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/** 观众登录：校验 BCrypt，签发本站 JWT，带上已绑定的平台 UID。 */
@RestController
@RequestMapping("/api/viewer")
public class ViewerAuthController {

    private static final Logger log = LoggerFactory.getLogger(ViewerAuthController.class);

    private final ViewerMapper viewerMapper;
    private final PasswordEncoder passwordEncoder;
    private final String jwtSecret;
    private final long ttlMillis;

    public ViewerAuthController(ViewerMapper viewerMapper, PasswordEncoder passwordEncoder,
                                @Value("${adput.video.jwt-secret}") String jwtSecret,
                                @Value("${adput.video.jwt-ttl-millis:28800000}") long ttlMillis) {
        this.viewerMapper = viewerMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtSecret = jwtSecret;
        this.ttlMillis = ttlMillis;
    }

    @PostMapping("/login")
    public ApiResult<LoginResult> login(@RequestBody LoginRequest request) {
        if (request.username() == null || request.password() == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "用户名与密码不能为空");
        }
        String name = request.username().trim();
        Viewer viewer = viewerMapper.selectByUsername(name);
        if (viewer == null || !passwordEncoder.matches(request.password(), viewer.getPasswordHash())) {
            log.info("登录失败 site=video username={} reason=用户名或密码错误", name);
            throw new BizException(ErrorCode.SIGN_INVALID, "用户名或密码错误");
        }
        LoginResult result = tokenOf(viewer);
        log.info("登录成功 site=video username={} uid={}", name, result.uid());
        return ApiResult.ok(result);
    }

    /**
     * 观众注册：账号 3-32 位字母数字下划线，口令至少 8 位，BCrypt 存储；
     * 注册成功后直接返回登录态（与登录同结构）。
     */
    @PostMapping("/register")
    public ApiResult<LoginResult> register(@RequestBody RegisterRequest request) {
        if (request.username() == null || request.username().isBlank()
                || request.password() == null || request.password().isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "用户名与密码不能为空");
        }
        String name = request.username().trim();
        if (!name.matches("[A-Za-z0-9_]{3,32}")) {
            throw new BizException(ErrorCode.PARAM_INVALID, "账号需为 3-32 位字母、数字或下划线");
        }
        if (request.password().length() < 8) {
            throw new BizException(ErrorCode.PARAM_INVALID, "密码至少 8 位");
        }
        if (viewerMapper.selectByUsername(name) != null) {
            log.info("注册失败 site=video username={} reason=账号已被占用", name);
            throw new BizException(ErrorCode.STATE_CONFLICT, "账号已被占用，请换一个");
        }
        Viewer viewer = new Viewer();
        viewer.setUsername(name);
        viewer.setNickname(request.nickname() == null || request.nickname().isBlank()
                ? name : request.nickname().trim());
        viewer.setPasswordHash(passwordEncoder.encode(request.password()));
        viewerMapper.insert(viewer);
        LoginResult result = tokenOf(viewer);
        log.info("注册成功 site=video username={} uid={}", name, result.uid());
        return ApiResult.ok(result);
    }

    private LoginResult tokenOf(Viewer viewer) {
        long now = System.currentTimeMillis();
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("sub", viewer.getId());
        claims.put("name", viewer.getUsername());
        claims.put("uid", viewer.getPlatformUid());
        claims.put("iat", now);
        claims.put("exp", now + ttlMillis);
        return new LoginResult(JwtCodec.encode(claims, jwtSecret), viewer.getPlatformUid());
    }

    /** 登录请求。 */
    public record LoginRequest(String username, String password) {
    }

    /** 注册请求。 */
    public record RegisterRequest(String username, String password, String nickname) {
    }

    /** 登录结果。 */
    public record LoginResult(String token, String uid) {
    }

    /** 观众账号（ad_video.reader）。 */
    @TableName("reader")
    public static class Viewer {

        @TableId(type = IdType.AUTO)
        private Long id;
        private String username;
        private String passwordHash;
        private String nickname;
        private String platformUid;
        private LocalDateTime createdAt;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getUsername() { return username; }
        public void setUsername(String username) { this.username = username; }
        public String getPasswordHash() { return passwordHash; }
        public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
        public String getNickname() { return nickname; }
        public void setNickname(String nickname) { this.nickname = nickname; }
        public String getPlatformUid() { return platformUid; }
        public void setPlatformUid(String platformUid) { this.platformUid = platformUid; }
        public LocalDateTime getCreatedAt() { return createdAt; }
        public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    }

    /** 观众 Mapper。 */
    @Mapper
    public interface ViewerMapper extends BaseMapper<Viewer> {

        @Select("SELECT * FROM reader WHERE username = #{username} LIMIT 1")
        Viewer selectByUsername(@Param("username") String username);
    }

    /** 密码编码器。 */
    @Configuration
    public static class PasswordConfig {

        @Bean
        public PasswordEncoder passwordEncoder() {
            return new BCryptPasswordEncoder();
        }
    }

    /** 登录用的 Content-Type 常量占位（避免未使用告警）。 */
    static final MediaType JSON = MediaType.APPLICATION_JSON;
}
