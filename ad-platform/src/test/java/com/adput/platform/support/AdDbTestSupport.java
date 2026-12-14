package com.adput.platform.support;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 测试自清理：每个用例前记录各表当前最大 id，用例结束后删掉 id 更大的行。
 *
 * <p>为什么需要：本机开发和测试共用同一个库（没有独立测试数据源），
 * 不清理的话每跑一次 `mvn test` 就会往开发库塞「测试广告」「管理端审核…」
 * 以及集成测试用的 itXXXXX 站点/会员，把演示数据搞乱。</p>
 *
 * <p>只删本用例新增的行（id 变大），既有演示数据与人工造的账号不受影响。</p>
 */
public abstract class AdDbTestSupport {

    private static final List<String> TABLES = List.of(
            "advertiser_ad", "ad_event", "ad_request_log", "ad_stat_daily",
            "budget_ledger", "settlement_daily", "ad_audit_log", "api_nonce",
            "ad_slot_assignment", "ad_slot",
            "member", "media_site", "sys_user", "user_interest", "user_profile", "behavior_log");

    private final Map<String, Long> baseline = new HashMap<>();

    @Autowired(required = false)
    private DataSource dataSource;

    @BeforeEach
    void snapshotMaxIds() {
        baseline.clear();
        if (dataSource == null) {
            return;
        }
        for (String table : TABLES) {
            Long max = maxId(table);
            if (max != null) {
                baseline.put(table, max);
            }
        }
    }

    @AfterEach
    void deleteInsertedRows() {
        if (dataSource == null || baseline.isEmpty()) {
            return;
        }
        for (Map.Entry<String, Long> entry : baseline.entrySet()) {
            try (Connection connection = dataSource.getConnection();
                 Statement statement = connection.createStatement()) {
                statement.executeUpdate("DELETE FROM " + entry.getKey() + " WHERE id > " + entry.getValue());
            } catch (Exception ignored) {
                // 表不存在或当前用例已自行清理：都不该让用例判失败
            }
        }
        baseline.clear();
    }

    private Long maxId(String table) {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery("SELECT COALESCE(MAX(id), 0) FROM " + table)) {
            return rs.next() ? rs.getLong(1) : null;
        } catch (Exception e) {
            return null;
        }
    }
}
