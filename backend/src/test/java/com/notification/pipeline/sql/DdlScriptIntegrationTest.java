package com.notification.pipeline.sql;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers(disabledWithoutDocker = true)
class DdlScriptIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");

    @Test
    void executesSchemaScriptAndCreatesRequiredIndexes() throws Exception {
        try (Connection connection = DriverManager.getConnection(
                postgres.getJdbcUrl(),
                postgres.getUsername(),
                postgres.getPassword()
        )) {
            ScriptUtils.executeSqlScript(connection, new FileSystemResource("../ddl/001_init.sql"));

            assertThat(indexExists(connection, "ix_notification_job_tenant_status_scheduled")).isTrue();
            assertThat(indexExists(connection, "ix_delivery_task_retry")).isTrue();
            assertThat(indexExists(connection, "ix_outbox_event_status_available")).isTrue();
            assertThat(indexExists(connection, "ix_delivery_attempt_task_attempted")).isTrue();
        }
    }

    private boolean indexExists(Connection connection, String indexName) throws Exception {
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(
                     "select 1 from pg_indexes where indexname = '" + indexName + "'"
             )) {
            return resultSet.next();
        }
    }
}
