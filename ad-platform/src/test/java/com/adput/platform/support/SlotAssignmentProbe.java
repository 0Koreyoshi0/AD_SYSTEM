package com.adput.platform.support;

import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.HashMap;
import java.util.Map;

/**
 * 直连数据源核对 {@code ad_slot_assignment} 的测试探针。
 *
 * <p>绑定现在按「用户 + 广告 + 站点」唯一：{@code uid} 为未登录请求固定为 {@code ANON}。</p>
 */
@Component
public class SlotAssignmentProbe {

    /** 用例里默认的测试用户。 */
    public static final String TEST_UID = "U-TEST";

    private final DataSource dataSource;

    public SlotAssignmentProbe(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /** 直接写一条绑定（用例预置前置状态用），归属测试用户。 */
    public void insertBinding(long adId, long mediaSiteId, String slotCode, String source) {
        insertBinding(TEST_UID, adId, mediaSiteId, slotCode, source);
    }

    /** 直接写一条绑定，指定用户。 */
    public void insertBinding(String uid, long adId, long mediaSiteId, String slotCode, String source) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO ad_slot_assignment (uid, ad_id, media_site_id, slot_code, source, assigned_at, expire_at) "
                             + "VALUES (?, ?, ?, ?, ?, NOW(), DATE_ADD(NOW(), INTERVAL 30 MINUTE)) "
                             + "ON DUPLICATE KEY UPDATE slot_code = VALUES(slot_code), expire_at = VALUES(expire_at)")) {
            statement.setString(1, uid);
            statement.setLong(2, adId);
            statement.setLong(3, mediaSiteId);
            statement.setString(4, slotCode);
            statement.setString(5, source);
            statement.executeUpdate();
        } catch (Exception e) {
            throw new IllegalStateException("写绑定失败：" + e.getMessage(), e);
        }
    }

    /** 把某条绑定改成已过期（验证 TTL 重排用）。 */
    public void expire(String uid, long adId) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE ad_slot_assignment SET expire_at = DATE_SUB(NOW(), INTERVAL 1 MINUTE) "
                             + "WHERE uid = ? AND ad_id = ?")) {
            statement.setString(1, uid);
            statement.setLong(2, adId);
            statement.executeUpdate();
        } catch (Exception e) {
            throw new IllegalStateException("改过期时间失败：" + e.getMessage(), e);
        }
    }

    /** 某条广告在某站点上绑定的广告位（任意用户）；没有绑定返回 null。 */
    public String boundSlot(long adId, long mediaSiteId) {
        return boundSlot(null, adId, mediaSiteId);
    }

    /** 某用户在某站点上给某条广告绑定的广告位；uid 为空表示不限用户。 */
    public String boundSlot(String uid, long adId, long mediaSiteId) {
        String sql = "SELECT slot_code FROM ad_slot_assignment WHERE ad_id = ? AND media_site_id = ?"
                + (uid == null ? "" : " AND uid = ?") + " ORDER BY id LIMIT 1";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, adId);
            statement.setLong(2, mediaSiteId);
            if (uid != null) {
                statement.setString(3, uid);
            }
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        } catch (Exception e) {
            throw new IllegalStateException("查绑定失败：" + e.getMessage(), e);
        }
    }

    /** 某条广告在某站点上的绑定条数。 */
    public int bindingCount(long adId, long mediaSiteId) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT COUNT(*) FROM ad_slot_assignment WHERE ad_id = ? AND media_site_id = ?")) {
            statement.setLong(1, adId);
            statement.setLong(2, mediaSiteId);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (Exception e) {
            throw new IllegalStateException("查绑定失败：" + e.getMessage(), e);
        }
    }

    /** 某条广告的绑定总条数（跨站占位用）。 */
    public int bindingCount(long adId) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT COUNT(*) FROM ad_slot_assignment WHERE ad_id = ?")) {
            statement.setLong(1, adId);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (Exception e) {
            throw new IllegalStateException("查绑定失败：" + e.getMessage(), e);
        }
    }

    /** 某用户的绑定总条数（行为上报清理校验用）。 */
    public int bindingCountOfUid(String uid) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT COUNT(*) FROM ad_slot_assignment WHERE uid = ?")) {
            statement.setString(1, uid);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (Exception e) {
            throw new IllegalStateException("查绑定失败：" + e.getMessage(), e);
        }
    }

    /** 某站点当前的绑定快照：广告 ID → 所占广告位。 */
    public Map<Long, String> siteBindings(long mediaSiteId) {
        Map<Long, String> snapshot = new HashMap<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT ad_id, slot_code FROM ad_slot_assignment WHERE media_site_id = ?")) {
            statement.setLong(1, mediaSiteId);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    snapshot.put(rs.getLong(1), rs.getString(2));
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("查绑定快照失败：" + e.getMessage(), e);
        }
        return snapshot;
    }

    /** 清空全部绑定（用例前置）。 */
    public void clearAll() {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM ad_slot_assignment")) {
            statement.executeUpdate();
        } catch (Exception e) {
            throw new IllegalStateException("清绑定失败：" + e.getMessage(), e);
        }
    }
}