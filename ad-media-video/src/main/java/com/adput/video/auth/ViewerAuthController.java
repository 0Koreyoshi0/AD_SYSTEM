package com.adput.video.auth;

import com.adput.common.api.ApiResult;
import com.adput.common.api.ErrorCode;
import com.adput.common.dto.IdentityIssueResponse;
import com.adput.common.exception.BizException;
import com.adput.common.jwt.JwtCodec;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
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
import org.springframework.web.bind.annotation.RequestHeader;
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
    private final VideoIdentityClient identityClient;
    private final String jwtSecret;
    private final long ttlMillis;

    public ViewerAuthController(ViewerMapper viewerMapper, PasswordEncoder passwordEncoder,
                                VideoIdentityClient identityClient,
                                @Value("${adput.video.jwt-secret}") String jwtSecret,
                                @Value("${adput.video.jwt-ttl-millis:28800000}") long ttlMillis) {
        this.viewerMapper = viewerMapper;
        this.passwordEncoder = passwordEncoder;
        this.identityClient = identityClient;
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
        ensureUid(viewer);
        LoginResult result = tokenOf(viewer);
        log.info("登录成功 site=video username={} uid={}", name, result.uid());
        return ApiResult.ok(result);
    }

    /**
     * 绑定电商账号：把当前观众账号的推荐 UID 换成电商 UID，并合并观众原 UID 的兴趣。
     */
    @PostMapping("/bind")
    public ApiResult<Void> bind(@RequestHeader(value = "Authorization", required = false) String authorization,
                                @RequestBody BindRequest request) {
        String prefix = "Bearer ";
        if (authorization == null || !authorization.regionMatches(true, 0, prefix, 0, prefix.length())) {
            throw new BizException(ErrorCode.SIGN_INVALID, "缺少 Authorization: Bearer token");
        }
        Map<String, Object> claims = JwtCodec.decode(authorization.substring(prefix.length()).trim(), jwtSecret);
        long viewerId = JwtCodec.asLong(claims.get("sub"));
        if (request == null || request.uid() == null || request.uid().isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "uid 不能为空");
        }
        Viewer viewer = viewerMapper.selectById(viewerId);
        if (viewer == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "观众不存在");
        }
        String newUid = request.uid().trim();
        String oldUid = viewer.getPlatformUid();
        viewerMapper.bindUid(viewerId, newUid);
        if (oldUid != null && !oldUid.isBlank() && !oldUid.equals(newUid)) {
            boolean merged = identityClient.merge(oldUid, newUid);
            log.info("观众绑定电商账号 site=video viewerId={} oldUid={} newUid={} merged={}",
                    viewerId, oldUid, newUid, merged);
        } else {
            log.info("观众绑定电商账号 site=video viewerId={} uid={}", viewerId, newUid);
        }
        return ApiResult.ok(null);
    }

    /** 绑定请求体：电商账号的全局 UID。 */
    public record BindRequest(String uid) {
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
        ensureUid(viewer);
        LoginResult result = tokenOf(viewer);
        log.info("注册成功 site=video username={} uid={}", name, result.uid());
        return ApiResult.ok(result);
    }

    /** 没有 UID 时向平台签发，并把结果写回账号；平台不可达则降级（uid 为空）。 */
    private void ensureUid(Viewer viewer) {
        if (viewer.getPlatformUid() != null && !viewer.getPlatformUid().isBlank()) {
            return;
        }
        try {
            IdentityIssueResponse issued = identityClient.issue(String.valueOf(viewer.getId()), viewer.getNickname());
            if (issued != null && issued.uid() != null && !issued.uid().isBlank()) {
                viewer.setPlatformUid(issued.uid());
                viewerMapper.updatePlatformUid(viewer.getId(), issued.uid());
            }
        } catch (RuntimeException e) {
            log.warn("平台身份服务不可达，观众 {} 的 uid 降级为空：{}", viewer.getId(), e.toString());
        }
    }

    private LoginResult tokenOf(Viewer viewer) {
        long now = System.currentTimeMillis();
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("sub", viewer.getId());
        claims.put("name", viewer.getUsername());
        claims.put("uid", viewer.getPlatformUid());
        claims.put("iat", now);
        claims.put("exp", now + ttlMillis);
        return new LoginResult(JwtCodec.encode(claims, jwtSecret), viewer.getPlatformUid(), viewer.getBoundUid());
    }

    /** 登录请求。 */
    public record LoginRequest(String username, String password) {
    }

    /** 注册请求。 */
    public record RegisterRequest(String username, String password, String nickname) {
    }

    /** 登录结果。 */
    public record LoginResult(String token, String uid, String boundUid) {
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
        /** 绑定的电商全局 UID；NULL 表示未绑定。 */
        private String boundUid;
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
        public String getBoundUid() { return boundUid; }
        public void setBoundUid(String boundUid) { this.boundUid = boundUid; }
        public LocalDateTime getCreatedAt() { return createdAt; }
        public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    }

    /** 观众 Mapper。 */
    @Mapper
    public interface ViewerMapper extends BaseMapper<Viewer> {

        @Select("SELECT * FROM reader WHERE username = #{username} LIMIT 1")
        Viewer selectByUsername(@Param("username") String username);

        @Update("UPDATE reader SET platform_uid = #{uid} WHERE id = #{id}")
        int updatePlatformUid(@Param("id") Long id, @Param("uid") String uid);

        @Update("UPDATE reader SET platform_uid = #{uid}, bound_uid = #{uid} WHERE id = #{id}")
        int bindUid(@Param("id") Long id, @Param("uid") String uid);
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
