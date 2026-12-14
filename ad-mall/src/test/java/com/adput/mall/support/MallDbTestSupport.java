package com.adput.mall.support;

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
 * <p>电商站测试会往开发库写 ad_ref（有的还是打桩平台返回的假广告 id）、
 * 造测试商家和商品；不清理就会留下「平台查不到」的僵尸引用。
 * 只删本用例新增的行，既有演示数据不受影响。</p>
 */
public abstract class MallDbTestSupport {

    private static final List<String> TABLES = List.of("ad_ref", "merchant", "browse_log", "product");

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
