package ru.mediahub;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Testcontainers
@Import(MongoTestConfiguration.class)
class FlywayIntegrationTest {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Test
    void upgradesSchemaWithoutLosingExistingContent(@Autowired JdbcTemplate jdbc) {
        var flyway = Flyway.configure().dataSource(jdbc.getDataSource()).schemas("upgrade");
        assertThat(flyway.target("1").load().migrate().targetSchemaVersion).isEqualTo("1");
        jdbc.update("""
                insert into upgrade.articles (title, text, author, publication_date)
                values ('Article', 'Text', 'Author', date '2026-01-01')
                """);
        var articles = jdbc.queryForList("select * from upgrade.articles");

        assertThat(flyway.target("1.1").load().migrate().targetSchemaVersion).isEqualTo("1.1");
        assertThat(jdbc.queryForList("select * from upgrade.articles")).isEqualTo(articles);

        assertThat(flyway.target("2").load().migrate().targetSchemaVersion).isEqualTo("2");
        assertThat(jdbc.queryForList("select * from upgrade.articles")).isEqualTo(articles);
        jdbc.update("""
                insert into upgrade.videos (title, url, duration_seconds)
                values ('Video', 'https://example.org/video', 60)
                """);
        var videos = jdbc.queryForList("select * from upgrade.videos");

        assertThat(flyway.target("3").load().migrate().targetSchemaVersion).isEqualTo("3");
        assertThat(jdbc.queryForList("select * from upgrade.articles")).isEqualTo(articles);
        assertThat(jdbc.queryForList("select * from upgrade.videos")).isEqualTo(videos);
    }

    @Test
    void createsSchemaHistoryOnStartup(@Autowired JdbcTemplate jdbc) {
        Boolean exists = jdbc.queryForObject(
                "select to_regclass('flyway_schema_history') is not null", Boolean.class);

        assertThat(exists).isTrue();
    }
}
