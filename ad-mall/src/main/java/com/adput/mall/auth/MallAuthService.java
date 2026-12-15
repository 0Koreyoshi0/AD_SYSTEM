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
        if (userType == null) {
            return merchantMapper.selectByUsername(name) != null
                    ? loginMerchant(name, password) : loginConsumer(name, password);
        }
        return userType == UserType.MERCHANT ? loginMerchant(name, password) : loginConsumer(name, password);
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
