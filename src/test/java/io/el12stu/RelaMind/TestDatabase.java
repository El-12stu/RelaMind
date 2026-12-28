package io.el12stu.RelaMind;

import org.flywaydb.core.Flyway;

import javax.sql.DataSource;

public final class TestDatabase {
    private TestDatabase() {}

    public static void migrate(DataSource dataSource) {
        Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .baselineOnMigrate(true)
                .baselineVersion("0")
                .load()
                .migrate();
    }
}
