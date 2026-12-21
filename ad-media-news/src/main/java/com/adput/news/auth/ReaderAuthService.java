package com.adput.news.auth;

import com.adput.common.jwt.JwtCodec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import com.adput.common.api.ErrorCode;
import com.adput.common.dto.IdentityIssueResponse;
import com.adput.common.exception.BizException;

import java.util.LinkedHashMap;
import java.util.Map;

/** 读者登录：本站 JWT + 首次登录绑定平台 UID（平台不可达则降级）。 */
@Service
public class ReaderAuthService {

    private static final Logger log = LoggerFactory.getLogger(ReaderAuthService.class);

    private final ReaderMapper readerMapper;
    private final NewsIdentityClient identityClient;
    private final PasswordEncoder passwordEncoder;
    private final String jwtSecret;
    private final long ttlMillis;

    public ReaderAuthService(ReaderMapper readerMapper, NewsIdentityClient identityClient,
                             PasswordEncoder passwordEncoder,
                             @Value("${adput.news.jwt-secret}") String jwtSecret,
                             @Value("${adput.news.jwt-ttl-millis:28800000}") long ttlMillis) {
        this.readerMapper = readerMapper;
        this.identityClient = identityClient;
        this.passwordEncoder = passwordEncoder;
        this.jwtSecret = jwtSecret;
        this.ttlMillis = ttlMillis;
    }

    public LoginResult login(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "用户名与密码不能为空");
        }
        String name = username.trim();
        Reader reader = readerMapper.selectByUsername(name);
        if (reader == null || !passwordEncoder.matches(password, reader.getPasswordHash())) {
            log.info("登录失败 site=news username={} reason=用户名或密码错误", name);
            throw new BizException(ErrorCode.SIGN_INVALID, "用户名或密码错误");
        }
        String uid = reader.getPlatformUid();
        boolean degraded = false;
        if (uid == null || uid.isBlank()) {
            try {
                IdentityIssueResponse issued = identityClient.issue(String.valueOf(reader.getId()), reader.getNickname());
                if (issued != null && issued.uid() != null && !issued.uid().isBlank()) {
                    uid = issued.uid();
                    readerMapper.updatePlatformUid(reader.getId(), uid);
                } else {
                    degraded = true;
                }
            } catch (RuntimeException e) {
                degraded = true;
            }
        }
        long now = System.currentTimeMillis();
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("sub", reader.getId());
        claims.put("name", reader.getUsername());
        claims.put("uid", uid);
        claims.put("iat", now);
        claims.put("exp", now + ttlMillis);
        log.info("登录成功 site=news username={} uid={} degraded={}", name, uid, degraded);
        return new LoginResult(JwtCodec.encode(claims, jwtSecret), uid, degraded, reader.getBoundUid());
    }

    /**
     * 绑定电商账号：把该读者的推荐 UID 换成电商 UID，并把读者自己 UID 的兴趣合并过去。
     * 绑定后投放用电商 UID；再次绑定（已绑定的再点广告不会走到这）直接覆盖。
     */
    public void bind(long readerId, String mallUid) {
        if (mallUid == null || mallUid.isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "uid 不能为空");
        }
        Reader reader = readerMapper.selectById(readerId);
        if (reader == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "读者不存在");
        }
        String newUid = mallUid.trim();
        String oldUid = reader.getPlatformUid();
        readerMapper.bindUid(readerId, newUid);
        if (oldUid != null && !oldUid.isBlank() && !oldUid.equals(newUid)) {
            boolean merged = identityClient.merge(oldUid, newUid);
            log.info("读者绑定电商账号 site=news readerId={} oldUid={} newUid={} merged={}",
                    readerId, oldUid, newUid, merged);
        } else {
            log.info("读者绑定电商账号 site=news readerId={} uid={}", readerId, newUid);
        }
    }

    /**
     * 注册读者账号。账号 3-32 位字母数字下划线，口令至少 8 位，BCrypt 存储；
     * 注册成功后直接登录（与 login 同结构，含首次绑定的平台 UID）。
     */
    public LoginResult register(String username, String password, String nickname) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "用户名与密码不能为空");
        }
        String name = username.trim();
        if (!name.matches("[A-Za-z0-9_]{3,32}")) {
            throw new BizException(ErrorCode.PARAM_INVALID, "账号需为 3-32 位字母、数字或下划线");
        }
        if (password.length() < 8) {
            throw new BizException(ErrorCode.PARAM_INVALID, "密码至少 8 位");
        }
        if (readerMapper.selectByUsername(name) != null) {
            log.info("注册失败 site=news username={} reason=账号已被占用", name);
            throw new BizException(ErrorCode.STATE_CONFLICT, "账号已被占用，请换一个");
        }
        Reader reader = new Reader();
        reader.setUsername(name);
        reader.setNickname(nickname == null || nickname.isBlank() ? name : nickname.trim());
        reader.setPasswordHash(passwordEncoder.encode(password));
        readerMapper.insert(reader);
        LoginResult result = login(name, password);
        log.info("注册成功 site=news username={} uid={}", name, result.uid());
        return result;
    }

    /** 登录结果。 */
    public record LoginResult(String token, String uid, boolean degraded, String boundUid) {
    }
}
