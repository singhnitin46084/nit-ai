package com.nitai.database;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.UUID;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

class DatabaseMigrationIntegrationTest {

    @Test
    void migratesAnEmptyDatabaseToTheCurrentSchema() throws Exception {
        String jdbcUrl = newDatabaseUrl();

        Flyway.configure()
                .dataSource(jdbcUrl, "sa", "")
                .locations("classpath:db/migration")
                .load()
                .migrate();

        try (Connection connection = DriverManager.getConnection(jdbcUrl, "sa", "");
                ResultSet columns = connection.getMetaData().getColumns(null, "PUBLIC", "MESSAGES", null)) {
            boolean statusIsNotNullable = false;
            boolean createdAtIsNotNullable = false;
            while (columns.next()) {
                String column = columns.getString("COLUMN_NAME");
                if ("STATUS".equalsIgnoreCase(column)) {
                    statusIsNotNullable = columns.getInt("NULLABLE") == DatabaseMetaData.columnNoNulls;
                } else if ("CREATED_AT".equalsIgnoreCase(column)) {
                    createdAtIsNotNullable = columns.getInt("NULLABLE") == DatabaseMetaData.columnNoNulls;
                }
            }

            assertThat(statusIsNotNullable).isTrue();
            assertThat(createdAtIsNotNullable).isTrue();
        }

        try (Connection connection = DriverManager.getConnection(jdbcUrl, "sa", "");
                ResultSet activityTable = connection.getMetaData()
                        .getTables(null, "PUBLIC", "ACTIVITY_EVENTS", new String[] {"TABLE"})) {
            assertThat(activityTable.next()).isTrue();
        }

        try (Connection connection = DriverManager.getConnection(jdbcUrl, "sa", "");
                ResultSet outboundActionsTable = connection.getMetaData()
                        .getTables(null, "PUBLIC", "OUTBOUND_ACTIONS", new String[] {"TABLE"})) {
            assertThat(outboundActionsTable.next()).isTrue();
        }
    }

    @Test
    void baselinesAndUpgradesTheExistingManualSchemaWithoutLosingRows() throws Exception {
        String jdbcUrl = newDatabaseUrl();
        try (Connection connection = DriverManager.getConnection(jdbcUrl, "sa", "");
                Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE messages (
                      id BIGINT NOT NULL AUTO_INCREMENT,
                      sender VARCHAR(100) NOT NULL,
                      channel VARCHAR(50) NOT NULL,
                      message_text TEXT NOT NULL,
                      draft TEXT NULL,
                      status VARCHAR(20) NULL DEFAULT 'PENDING',
                      created_at DATETIME NULL,
                      PRIMARY KEY (id)
                    )
                    """);
            try (PreparedStatement insert = connection.prepareStatement(
                    "INSERT INTO messages (sender, channel, message_text, draft, status, created_at) "
                            + "VALUES (?, ?, ?, ?, ?, ?)")) {
                insert.setString(1, "local test");
                insert.setString(2, "email");
                insert.setString(3, "existing row");
                insert.setString(4, "existing draft");
                insert.setNull(5, java.sql.Types.VARCHAR);
                insert.setNull(6, java.sql.Types.TIMESTAMP);
                insert.executeUpdate();
            }
        }

        Flyway.configure()
                .dataSource(jdbcUrl, "sa", "")
                .locations("classpath:db/migration")
                .baselineOnMigrate(true)
                .baselineVersion("1")
                .load()
                .migrate();

        try (Connection connection = DriverManager.getConnection(jdbcUrl, "sa", "");
                Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery(
                        "SELECT sender, message_text, draft, status, created_at FROM messages WHERE id = 1")) {
            assertThat(row.next()).isTrue();
            assertThat(row.getString("sender")).isEqualTo("local test");
            assertThat(row.getString("message_text")).isEqualTo("existing row");
            assertThat(row.getString("draft")).isEqualTo("existing draft");
            assertThat(row.getString("status")).isEqualTo("PENDING");
            assertThat(row.getTimestamp("created_at")).isNotNull();
            assertThat(row.next()).isFalse();
        }
    }

    @Test
    void currentManualSchemaCanBeBaselinedWithoutReapplyingMigrations() throws Exception {
        String jdbcUrl = newDatabaseUrl();
        try (Connection connection = DriverManager.getConnection(jdbcUrl, "sa", "")) {
            for (String migration : new String[] {
                    "V1__create_messages.sql",
                    "V2__require_message_status_and_timestamp.sql",
                    "V3__create_activity_events.sql",
                    "V4__create_outbound_actions.sql",
                    "V5__create_local_accounts.sql"
            }) {
                ScriptUtils.executeSqlScript(
                        connection, new ClassPathResource("db/migration/" + migration));
            }
        }

        Flyway.configure()
                .dataSource(jdbcUrl, "sa", "")
                .locations("classpath:db/migration")
                .baselineOnMigrate(true)
                .baselineVersion("5")
                .load()
                .migrate();

        try (Connection connection = DriverManager.getConnection(jdbcUrl, "sa", "");
                Statement statement = connection.createStatement();
                ResultSet baseline = statement.executeQuery(
                        "SELECT \"version\" FROM \"flyway_schema_history\" WHERE \"type\" = 'BASELINE'")) {
            assertThat(baseline.next()).isTrue();
            assertThat(baseline.getString("version")).isEqualTo("5");
            try (ResultSet outboundActions = connection.getMetaData()
                    .getTables(null, "PUBLIC", "OUTBOUND_ACTIONS", new String[] {"TABLE"})) {
                assertThat(outboundActions.next()).isTrue();
            }
            try (ResultSet localAccounts = connection.getMetaData()
                    .getTables(null, "PUBLIC", "LOCAL_ACCOUNTS", new String[] {"TABLE"})) {
                assertThat(localAccounts.next()).isTrue();
            }
        }
    }

    private String newDatabaseUrl() {
        return "jdbc:h2:mem:migration_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    }
}
