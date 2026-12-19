package com.adput.mall.auth;

import com.adput.common.api.ErrorCode;
import com.adput.common.constant.UserType;
import com.adput.common.dto.IdentityIssueResponse;
import com.adput.common.exception.BizException;
import com.adput.mall.auth.dto.MallLoginResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * 电商站登录。消费者/商家首次登录时向平台换取全局 UID；
 * 平台不可达则降级（登录成功、uid=null），不阻塞站点自身业务。
 */
@Service
public class MallAuthService {

    private static final Logger log = LoggerFactory.getLogger(MallAuthService.class);

    private final MerchantMapper merchantMapper;
    private final ConsumerMapper consumerMapper;
    private final MallIdentityClient identityClient;
    private final MallJwtService mallJwtService;
    private final PasswordEncoder passwordEncoder;

    public MallAuthService(MerchantMapper merchantMapper, ConsumerMapper consumerMapper,
                           MallIdentityClient identityClient, MallJwtService mallJwtService,
                           PasswordEncoder passwordEncoder) {
        this.merchantMapper = merchantMapper;
        this.consumerMapper = consumerMapper;
        this.identityClient = identityClient;
        this.mallJwtService = mallJwtService;
        this.passwordEncoder = passwordEncoder;
    }

    public MallLoginResponse login(String username, String password, String userTypeRaw) {
        if (isBlank(username) || isBlank(password)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "用户名与密码不能为空");
        }
        String name = username.trim();
        UserType userType = parseType(userTypeRaw);
        try {
            MallLoginResponse response;
            if (userType == null) {
                response = merchantMapper.selectByUsername(name) != null
                        ? loginMerchant(name, password) : loginConsumer(name, password);
            } else {
                response = userType == UserType.MERCHANT ? loginMerchant(name, password) : loginConsumer(name, password);
            }
            log.info("登录成功 site=mall username={} userType={} uid={} degraded={}",
                    name, response.userType(), response.uid(), response.degraded());
            return response;
        } catch (BizException e) {
            log.info("登录失败 site=mall username={} code={} reason={}", name, e.errorCode().code(), e.getMessage());
            throw e;
        }
    }

    /**
     * 注册商家或消费者账号。两张表账号全局唯一：任一表已有同名账号都拒绝。
     * 口令用 BCrypt 存储，注册成功后签发本站 JWT（与登录同结构），方便前端直接进入登录态。
     */
    public MallLoginResponse register(String username, String password, String userTypeRaw,
                                      String merchantName, String nickname) {
        if (isBlank(username) || isBlank(password)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "用户名与密码不能为空");
        }
        String name = username.trim();
        validateFormat(name, password);
        UserType userType = parseType(userTypeRaw);
        if (userType == null) {
            userType = UserType.CONSUMER;
        }
        if (merchantMapper.selectByUsername(name) != null || consumerMapper.selectByUsername(name) != null) {
            log.info("注册失败 site=mall username={} reason=账号已被占用", name);
            throw new BizException(ErrorCode.STATE_CONFLICT, "账号已被占用，请换一个");
        }
        String hash = passwordEncoder.encode(password);
        if (userType == UserType.MERCHANT) {
            Merchant merchant = new Merchant();
            merchant.setUsername(name);
            merchant.setMerchantName(isBlank(merchantName) ? name : merchantName.trim());
            merchant.setPasswordHash(hash);
            merchant.setStatus(1);
            merchantMapper.insert(merchant);
            MallLoginResponse response = loginMerchant(name, password);
            log.info("注册成功 site=mall username={} userType=MERCHANT uid={}", name, response.uid());
            return response;
        }
        Consumer consumer = new Consumer();
        consumer.setUsername(name);
        consumer.setNickname(isBlank(nickname) ? name : nickname.trim());
        consumer.setPasswordHash(hash);
        consumer.setStatus(1);
        consumerMapper.insert(consumer);
        MallLoginResponse response = loginConsumer(name, password);
        log.info("注册成功 site=mall username={} userType=CONSUMER uid={}", name, response.uid());
        return response;
    }

    /** 账号 3-32 位字母数字下划线；口令至少 8 位。 */
    private void validateFormat(String username, String password) {
        if (!username.matches("[A-Za-z0-9_]{3,32}")) {
            throw new BizException(ErrorCode.PARAM_INVALID, "账号需为 3-32 位字母、数字或下划线");
        }
        if (password.length() < 8) {
            throw new BizException(ErrorCode.PARAM_INVALID, "密码至少 8 位");
        }
    }

    private MallLoginResponse loginMerchant(String username, String password) {
        Merchant merchant = merchantMapper.selectByUsername(username);
        if (merchant == null || merchant.getStatus() == null || merchant.getStatus() == 0
                || !passwordEncoder.matches(password, merchant.getPasswordHash())) {
            throw new BizException(ErrorCode.SIGN_INVALID, "用户名或密码错误");
        }
        Binding binding = ensureUid(merchant.getPlatformUid(), String.valueOf(merchant.getId()), merchant.getMerchantName());
        if (binding.uid != null && !binding.uid.equals(merchant.getPlatformUid())) {
            merchantMapper.updatePlatformUid(merchant.getId(), binding.uid);
        }
        return buildResponse(new MallLoginUser(merchant.getId(), UserType.MERCHANT, binding.uid, merchant.getUsername()), binding.degraded);
    }

    private MallLoginResponse loginConsumer(String username, String password) {
        Consumer consumer = consumerMapper.selectByUsername(username);
        if (consumer == null || consumer.getStatus() == null || consumer.getStatus() == 0
                || !passwordEncoder.matches(password, consumer.getPasswordHash())) {
            throw new BizException(ErrorCode.SIGN_INVALID, "用户名或密码错误");
        }
        Binding binding = ensureUid(consumer.getPlatformUid(), String.valueOf(consumer.getId()), consumer.getNickname());
        if (binding.uid != null && !binding.uid.equals(consumer.getPlatformUid())) {
            consumerMapper.updatePlatformUid(consumer.getId(), binding.uid);
        }
        return buildResponse(new MallLoginUser(consumer.getId(), UserType.CONSUMER, binding.uid, consumer.getUsername()), binding.degraded);
    }

    private MallLoginResponse buildResponse(MallLoginUser loginUser, boolean degraded) {
        return new MallLoginResponse(mallJwtService.sign(loginUser), loginUser.userType().name(), loginUser.uid(), degraded);
    }

    /** 已有 UID 直接用；否则调平台换取；平台异常则降级为 uid=null。 */
    private Binding ensureUid(String currentUid, String localUserId, String localUserName) {
        if (currentUid != null && !currentUid.isBlank()) {
            return new Binding(currentUid, false);
        }
        try {
            IdentityIssueResponse issued = identityClient.issue(localUserId, localUserName);
            if (issued == null || issued.uid() == null || issued.uid().isBlank()) {
                return new Binding(null, true);
            }
            return new Binding(issued.uid(), false);
        } catch (RuntimeException e) {
            log.warn("平台身份服务不可达，登录降级：localUserId={}, cause={}", localUserId, e.toString());
            return new Binding(null, true);
        }
    }

    /** 显式传入时按传入值校验；省略则返回 null，由调用方按账号自动识别。 */
    private UserType parseType(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            UserType type = UserType.valueOf(raw.trim().toUpperCase());
            if (type != UserType.MERCHANT && type != UserType.CONSUMER) {
                throw new BizException(ErrorCode.PARAM_INVALID, "userType 只能是 MERCHANT 或 CONSUMER");
            }
            return type;
        } catch (IllegalArgumentException e) {
            throw new BizException(ErrorCode.PARAM_INVALID, "userType 只能是 MERCHANT 或 CONSUMER");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private record Binding(String uid, boolean degraded) {
    }
}
