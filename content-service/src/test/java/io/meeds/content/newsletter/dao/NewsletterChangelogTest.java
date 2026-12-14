/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2026 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301, USA.
 */
package io.meeds.content.newsletter.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.meeds.content.newsletter.entity.NewsletterAudienceEntity;
import io.meeds.content.newsletter.entity.NewsletterCampaignAudienceEntity;
import io.meeds.content.newsletter.entity.NewsletterCampaignEntity;
import io.meeds.content.newsletter.entity.NewsletterEmailEntity;
import io.meeds.content.newsletter.entity.NewsletterEntity;
import io.meeds.content.newsletter.entity.NewsletterManagingSpaceEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Table;
import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;

/**
 * Runs content's master changelog on HSQLDB: a database that ran the links
 * changelog alone runs none of its changesets again, the newsletter tables
 * and sequences apply, roll back and apply again, each table holds every
 * column its entity maps, and the engine refuses the duplicates the unique
 * keys and foreign keys exist for. The other engines are not run here.
 */
class NewsletterChangelogTest {

  private static final String       MASTER_CHANGELOG     = "db/changelog/content-rdbms.db.changelog-master.xml";

  /** The path every existing database recorded the links changesets under */
  private static final String       LINKS_CHANGELOG      = "db/changelog/links-rdbms.db.changelog-1.0.0.xml";

  private static final String       NEWSLETTER_CHANGELOG = "db/changelog/newsletter-rdbms.db.changelog-1.0.0.xml";

  private static final String       FIRST_CHANGESET      = "1.0.0-exip-8.0.0.64-01";

  /**
   * Every attribute whose name ends in Type, in either quote: type,
   * newDataType, columnDataType, finalColumnType, newColumnDataType and any
   * other a Liquibase change reads a column type from
   */
  private static final Pattern      DECLARED_TYPE        = Pattern.compile("\\b(\\w*type)\\s*=\\s*(\"([^\"]*)\"|'([^']*)')",
                                                                           Pattern.CASE_INSENSITIVE);

  /** Raw SQL, whose column types no attribute check reads */
  private static final Pattern      RAW_SQL              = Pattern.compile("<\\s*(sql|sqlFile|createProcedure)\\b", Pattern.CASE_INSENSITIVE);

  /** Every rewrite of the generated SQL, whose text no attribute check reads */
  private static final Pattern      MODIFY_SQL           = Pattern.compile("<\\s*modifySql\\b.*?</\\s*modifySql\\s*>",
                                                                           Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

  /** The one rewrite the changelog makes: a MySQL table's engine and utf8mb4 charset */
  private static final String       TABLE_CHARSET_APPEND = """
      <modifySql dbms="mysql">
            <append value=" ENGINE=INNODB CHARSET=utf8mb4 COLLATE utf8mb4_unicode_ci" />
          </modifySql>""";

  /** The column types the newsletter changelog uses, spelled as it spells them */
  private static final Pattern      ALLOWED_TYPE         = Pattern.compile("BIGINT|INT|BOOLEAN|DATE|TIMESTAMP|VARCHAR\\(\\d+\\)");

  private static final List<String> TABLES               = List.of("NEWSLETTER_NEWSLETTERS",
                                                                   "NEWSLETTER_AUDIENCE",
                                                                   "NEWSLETTER_MANAGING_SPACES",
                                                                   "NEWSLETTER_EMAILS",
                                                                   "NEWSLETTER_CAMPAIGNS",
                                                                   "NEWSLETTER_CAMPAIGN_AUDIENCE");

  private static final List<String> SEQUENCES            = TABLES.stream().map(table -> "SEQ_" + table + "_ID").toList();

  private Connection                connection;

  @BeforeEach
  void openDatabase() throws SQLException {
    connection = DriverManager.getConnection("jdbc:hsqldb:mem:content-newsletters-changelog-" + System.nanoTime(), "sa", "");
  }

  @AfterEach
  void dropDatabase() throws SQLException {
    try (Statement statement = connection.createStatement()) {
      statement.execute("SHUTDOWN");
    }
    connection.close();
  }

  @Test
  void testUpgradedDatabaseRunsOnlyTheNewsletterChangesets() throws Exception {
    liquibase(LINKS_CHANGELOG).update(new Contexts(), new LabelExpression());
    int linksChangesets = count("SELECT COUNT(*) FROM DATABASECHANGELOG");
    assertTrue(linksChangesets > 0);
    assertEquals(linksChangesets, count("SELECT COUNT(*) FROM DATABASECHANGELOG WHERE FILENAME = '" + LINKS_CHANGELOG + "'"));

    liquibase(MASTER_CHANGELOG).update(new Contexts(), new LabelExpression());

    assertEquals(linksChangesets, count("SELECT COUNT(*) FROM DATABASECHANGELOG WHERE FILENAME = '" + LINKS_CHANGELOG + "'"));
    assertEquals(linksChangesets, count("SELECT COUNT(*) FROM DATABASECHANGELOG WHERE FILENAME <> '" + NEWSLETTER_CHANGELOG + "'"));
    assertEquals(12, count("SELECT COUNT(*) FROM DATABASECHANGELOG WHERE FILENAME = '" + NEWSLETTER_CHANGELOG + "'"));
    for (String table : TABLES) {
      assertTrue(tableExists(table), table);
    }
  }

  @Test
  void testChangelogRollsBackAndAppliesAgain() throws Exception {
    liquibase(MASTER_CHANGELOG).update(new Contexts(), new LabelExpression());
    assertNewsletterSchema(true);

    liquibase(MASTER_CHANGELOG).rollback(changesetsSince(FIRST_CHANGESET), new Contexts(), new LabelExpression());
    assertNewsletterSchema(false);
    assertTrue(tableExists("SOC_LINK_SETTINGS"));
    assertTrue(tableExists("CONTENT_BLOCKS"));

    liquibase(MASTER_CHANGELOG).update(new Contexts(), new LabelExpression());
    assertNewsletterSchema(true);
  }

  @Test
  void testTablesHoldEveryColumnTheEntitiesMap() throws Exception {
    liquibase(MASTER_CHANGELOG).update(new Contexts(), new LabelExpression());

    Map<Class<?>, Integer> mappedColumns = Map.of(NewsletterEntity.class, 12,
                                                  NewsletterAudienceEntity.class, 4,
                                                  NewsletterManagingSpaceEntity.class, 3,
                                                  NewsletterEmailEntity.class, 5,
                                                  NewsletterCampaignEntity.class, 9,
                                                  NewsletterCampaignAudienceEntity.class, 4);
    for (Map.Entry<Class<?>, Integer> entity : mappedColumns.entrySet()) {
      String table = entity.getKey().getAnnotation(Table.class).name();
      int mapped = 0;
      for (Field field : entity.getKey().getDeclaredFields()) {
        Column column = field.getAnnotation(Column.class);
        if (column != null) {
          mapped++;
          try (ResultSet rows = connection.getMetaData().getColumns(null, null, table, column.name())) {
            assertTrue(rows.next(), table + "." + column.name());
          }
        }
      }
      assertEquals(entity.getValue(), mapped, table);
    }
  }

  /**
   * On MySQL, Liquibase emits the national types (NVARCHAR, NCHAR, NCLOB and
   * their aliases) in a 3-byte charset whatever the table's charset, so a
   * text holding an emoji is refused there; this suite runs HSQLDB only and
   * cannot see it. Rather than chase every spelling Liquibase accepts for
   * them, every type the changelog declares, in any attribute whose name ends
   * in Type, must be one of the types the module uses; the changelog holds
   * no raw SQL, and its only rewrite of the generated SQL is a MySQL table's
   * engine and utf8mb4 charset: a changeset needing another type, raw SQL
   * or another rewrite changes this test knowingly.
   */
  @Test
  void testChangelogDeclaresOnlyTheTypesTheModuleUses() throws Exception {
    try (InputStream changelog = getClass().getClassLoader().getResourceAsStream(NEWSLETTER_CHANGELOG)) {
      String text = new String(changelog.readAllBytes(), StandardCharsets.UTF_8);
      Matcher declaredType = DECLARED_TYPE.matcher(text);
      int declared = 0;
      while (declaredType.find()) {
        declared++;
        String value = declaredType.group(3) != null ? declaredType.group(3) : declaredType.group(4);
        assertTrue(ALLOWED_TYPE.matcher(value).matches(), "type outside the module's own: " + declaredType.group());
      }
      assertTrue(declared > 0);
      assertFalse(RAW_SQL.matcher(text).find(), "raw SQL in the newsletter changelog");
      Matcher modifySql = MODIFY_SQL.matcher(text);
      int rewrites = 0;
      while (modifySql.find()) {
        rewrites++;
        assertEquals(TABLE_CHARSET_APPEND.strip().replaceAll("\\s+", " "),
                     modifySql.group().strip().replaceAll("\\s+", " "),
                     "a rewrite of the generated SQL other than the tables' charset");
      }
      assertEquals(TABLES.size(), rewrites);
    }
  }

  @Test
  void testEngineRefusesTwoNewslettersOfTheSameAddress() throws Exception {
    liquibase(MASTER_CHANGELOG).update(new Contexts(), new LabelExpression());
    insertNewsletter(1, "weekly-news");
    insertNewsletter(2, "monthly-news");

    assertRefused("UK_NEWSLETTER_NEWSLETTERS_ADDRESS", () -> insertNewsletter(3, "weekly-news"));
  }

  @Test
  void testEngineRefusesAnAddressTwiceInOneNewsletterWhateverItsCase() throws Exception {
    liquibase(MASTER_CHANGELOG).update(new Contexts(), new LabelExpression());
    insertNewsletter(1, "weekly-news");
    insertNewsletter(2, "monthly-news");
    execute("INSERT INTO NEWSLETTER_EMAILS (ID, NEWSLETTER_ID, ADDRESS, ADDRESS_LOWER) VALUES (1, 1, 'Reader@Example.com', 'reader@example.com')");
    execute("INSERT INTO NEWSLETTER_EMAILS (ID, NEWSLETTER_ID, ADDRESS, ADDRESS_LOWER) VALUES (2, 2, 'reader@example.com', 'reader@example.com')");

    assertRefused("UK_NEWSLETTER_EMAILS_ADDRESS",
                  () -> execute("INSERT INTO NEWSLETTER_EMAILS (ID, NEWSLETTER_ID, ADDRESS, ADDRESS_LOWER) VALUES (3, 1, 'reader@example.com', 'reader@example.com')"));
  }

  @Test
  void testEngineRefusesASpaceTwiceAmongOneNewsletterManagingSpaces() throws Exception {
    liquibase(MASTER_CHANGELOG).update(new Contexts(), new LabelExpression());
    insertNewsletter(1, "weekly-news");
    insertNewsletter(2, "monthly-news");
    execute("INSERT INTO NEWSLETTER_MANAGING_SPACES (ID, NEWSLETTER_ID, SPACE_ID) VALUES (1, 1, 5)");
    execute("INSERT INTO NEWSLETTER_MANAGING_SPACES (ID, NEWSLETTER_ID, SPACE_ID) VALUES (2, 2, 5)");

    assertRefused("UK_NEWSLETTER_MANAGING_SPACES",
                  () -> execute("INSERT INTO NEWSLETTER_MANAGING_SPACES (ID, NEWSLETTER_ID, SPACE_ID) VALUES (3, 1, 5)"));
  }

  @Test
  void testEngineRefusesTwoCampaignsOfOneDateAndSuffixButNotTwoTests() throws Exception {
    liquibase(MASTER_CHANGELOG).update(new Contexts(), new LabelExpression());
    insertNewsletter(1, "weekly-news");
    insertCampaign(1, "CAMPAIGN", "DATE '2026-12-14'", 1, "request-1");
    insertCampaign(2, "CAMPAIGN", "DATE '2026-12-14'", 2, "request-2");
    insertCampaign(3, "TEST", "NULL", 1, "request-3");
    insertCampaign(4, "TEST", "NULL", 1, "request-4");

    assertRefused("UK_NEWSLETTER_CAMPAIGNS_DATE", () -> insertCampaign(5, "CAMPAIGN", "DATE '2026-12-14'", 2, "request-5"));
    assertRefused("UK_NEWSLETTER_CAMPAIGNS_REQUEST", () -> insertCampaign(6, "CAMPAIGN", "DATE '2026-12-15'", 1, "request-1"));
  }

  @Test
  void testEngineRefusesRowsOfAMissingNewsletterOrCampaign() throws Exception {
    liquibase(MASTER_CHANGELOG).update(new Contexts(), new LabelExpression());

    assertRefused("FK_NEWSLETTER_AUDIENCE_NEWSLETTER",
                  () -> execute("INSERT INTO NEWSLETTER_AUDIENCE (ID, NEWSLETTER_ID, KIND) VALUES (1, 99, 'ALL_USERS')"));
    assertRefused("FK_NEWSLETTER_MANAGING_SPACES_NEWSLETTER",
                  () -> execute("INSERT INTO NEWSLETTER_MANAGING_SPACES (ID, NEWSLETTER_ID, SPACE_ID) VALUES (1, 99, 1)"));
    assertRefused("FK_NEWSLETTER_EMAILS_NEWSLETTER",
                  () -> execute("INSERT INTO NEWSLETTER_EMAILS (ID, NEWSLETTER_ID, ADDRESS, ADDRESS_LOWER) VALUES (1, 99, 'a@b.c', 'a@b.c')"));
    assertRefused("FK_NEWSLETTER_CAMPAIGNS_NEWSLETTER", () -> insertCampaign(1, "CAMPAIGN", "DATE '2026-12-14'", 1, "request-1"));
    assertRefused("FK_NEWSLETTER_CAMPAIGN_AUDIENCE_CAMPAIGN",
                  () -> execute("INSERT INTO NEWSLETTER_CAMPAIGN_AUDIENCE (ID, CAMPAIGN_ID, KIND) VALUES (1, 99, 'PUBLIC')"));
  }

  private void assertNewsletterSchema(boolean present) throws SQLException {
    for (String table : TABLES) {
      assertEquals(present, tableExists(table), table);
    }
    for (String sequence : SEQUENCES) {
      assertEquals(present, sequenceExists(sequence), sequence);
    }
  }

  private void assertRefused(String constraint, SqlStatement statement) {
    SQLException refused = assertThrows(SQLException.class, statement::run);
    assertTrue(refused.getMessage().toUpperCase().contains(constraint), refused.getMessage());
  }

  private Liquibase liquibase(String changelog) throws Exception {
    Database database = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(connection));
    return new Liquibase(changelog, new ClassLoaderResourceAccessor(), database);
  }

  /**
   * @return how many changesets ran from the given one to the end of the
   *         changelog: later deliveries add theirs after it
   */
  private int changesetsSince(String firstId) throws SQLException {
    return count("SELECT COUNT(*) FROM DATABASECHANGELOG WHERE ORDEREXECUTED >= "
        + "(SELECT ORDEREXECUTED FROM DATABASECHANGELOG WHERE ID = '" + firstId + "')");
  }

  private void insertNewsletter(long id, String address) throws SQLException {
    execute("INSERT INTO NEWSLETTER_NEWSLETTERS (ID, NAME, ADDRESS, AUDIENCE_TYPE, CREATOR_ID, STATUS) VALUES (" + id
        + ", 'Newsletter " + id + "', '" + address + "', 'ALL_USERS', 1, 'DRAFT')");
  }

  private void insertCampaign(long id, String kind, String date, int suffix, String requestId) throws SQLException {
    execute("INSERT INTO NEWSLETTER_CAMPAIGNS (ID, NEWSLETTER_ID, KIND, CAMPAIGN_DATE, DATE_SUFFIX, REQUEST_ID, STATUS) VALUES (" + id
        + ", 1, '" + kind + "', " + date + ", " + suffix + ", '" + requestId + "', 'PREPARING')");
  }

  private void execute(String sql) throws SQLException {
    try (Statement statement = connection.createStatement()) {
      statement.executeUpdate(sql);
    }
  }

  private int count(String sql) throws SQLException {
    try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery(sql)) {
      rows.next();
      return rows.getInt(1);
    }
  }

  private boolean tableExists(String table) throws SQLException {
    try (ResultSet rows = connection.getMetaData().getTables(null, null, table, null)) {
      return rows.next();
    }
  }

  private boolean sequenceExists(String sequence) throws SQLException {
    return count("SELECT COUNT(*) FROM INFORMATION_SCHEMA.SEQUENCES WHERE SEQUENCE_NAME = '" + sequence + "'") > 0;
  }

  @FunctionalInterface
  private interface SqlStatement {
    void run() throws SQLException;
  }

}
