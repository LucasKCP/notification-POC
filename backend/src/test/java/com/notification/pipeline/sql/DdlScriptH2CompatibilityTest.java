package com.notification.pipeline.sql;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import static org.assertj.core.api.Assertions.assertThat;

class DdlScriptH2CompatibilityTest {

    private static final String H2_URL =
            "jdbc:h2:mem:notification_pipeline;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                    + "DEFAULT_NULL_ORDERING=HIGH;INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON";

    @Test
    void executesDdlDirectoryScriptsOnH2AndKeepsIdentityValuesInSync() throws Exception {
        try (Connection connection = DriverManager.getConnection(H2_URL, "sa", "")) {
            ScriptUtils.executeSqlScript(connection, new FileSystemResource("../ddl/001_init.sql"));
            ScriptUtils.executeSqlScript(connection, new FileSystemResource("../ddl/002_seed_dev.sql"));

            assertThat(countRows(connection, "tenant")).isEqualTo(2);
            assertThat(countRows(connection, "admin_user")).isEqualTo(1);
            assertThat(countRows(connection, "recipient_contact")).isEqualTo(4);
            assertThat(countRows(connection, "device_token")).isEqualTo(4);

            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("""
                        insert into tenant (code, name, status, monthly_campaign_limit, monthly_message_limit, created_at, updated_at)
                        values ('new-app', 'New App', 'ACTIVE', 100, 10000, current_timestamp, current_timestamp)
                        """);
            }

            assertThat(maxId(connection, "tenant")).isEqualTo(3L);
        }
    }

    private long countRows(Connection connection, String tableName) throws Exception {
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("select count(*) from " + tableName)) {
            resultSet.next();
            return resultSet.getLong(1);
        }
    }

    private long maxId(Connection connection, String tableName) throws Exception {
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("select max(id) from " + tableName)) {
            resultSet.next();
            return resultSet.getLong(1);
        }
    }
}
