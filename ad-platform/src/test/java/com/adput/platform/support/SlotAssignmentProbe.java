package com.adput.platform.support;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.HashMap;
import java.util.Map;

/**
 * 直连数据源核对 {@code ad_slot_assignment} 的测试探针。
 *
 * <p>为什么不用 Mapper：用例要验证的是「绑定表在真实库里到底写了什么」，
 * 走原生 SQL 才能保证断言不受生产代码（Mapper/Service）写法的影响——
 * 实现写坏时，跟着一起写坏的 Mapper 不会顺手把断言也改绿。</p>
 */
public class SlotAssignmentProbe {

    private final DataSource dataSource;

    public SlotAssignmentProbe(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /** 直接写一条绑定（用例预置前置状态用）。 */
    public void insertBinding(long adId, long mediaSiteId, String slotCode, String source) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO ad_slot_assignment (ad_id, media_site_id, slot_code, source, assigned_at) "
                             + "VALUES (?, ?, ?, ?, NOW()) "
                             + "ON DUPLICATE KEY UPDATE slot_code = VALUES(slot_code)")) {
            statement.setLong(1, adId);
            statement.setLong(2, mediaSiteId);
            statement.setString(3, slotCode);
            statement.setString(4, source);
            statement.executeUpdate();
        } catch (Exception e) {
            throw new IllegalStateException("写绑定失败：" + e.getMessage(), e);
        }
    }

    /** 某条广告在某站点上绑定的广告位；没有绑定返回 null。 */
    public String boundSlot(long adId, long mediaSiteId) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT slot_code FROM ad_slot_assignment WHERE ad_id = ? AND media_site_id = ?")) {
            statement.setLong(1, adId);
            statement.setLong(2, mediaSiteId);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        } catch (Exception e) {
            throw new IllegalStateException("查绑定失败：" + e.getMessage(), e);
        }
    }

    /** 某条广告在某站点上的绑定条数（不变式要求 ≤ 1）。 */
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
            throw new IllegalStateException("查绑定失败：" + e.getMessage(), e);
        }
        return snapshot;
    }
}
