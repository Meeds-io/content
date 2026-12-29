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
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import io.meeds.content.newsletter.entity.NewsletterAudienceEntity;
import io.meeds.content.newsletter.entity.NewsletterCampaignAudienceEntity;
import io.meeds.content.newsletter.entity.NewsletterCampaignEmailEntity;
import io.meeds.content.newsletter.entity.NewsletterCampaignEntity;
import io.meeds.content.newsletter.entity.NewsletterCampaignFileEntity;
import io.meeds.content.newsletter.entity.NewsletterCampaignItemEntity;
import io.meeds.content.newsletter.entity.NewsletterCampaignLinkReaderEntity;
import io.meeds.content.newsletter.entity.NewsletterCampaignStatEntity;
import io.meeds.content.newsletter.entity.NewsletterDeliveryEntity;
import io.meeds.content.newsletter.entity.NewsletterEmailEntity;
import io.meeds.content.newsletter.entity.NewsletterEntity;
import io.meeds.content.newsletter.entity.NewsletterLiveSettingEntity;
import io.meeds.content.newsletter.entity.NewsletterManagingSpaceEntity;
import io.meeds.content.newsletter.entity.NewsletterPageEntity;
import io.meeds.content.newsletter.entity.NewsletterSiteEntity;
import io.meeds.content.newsletter.entity.NewsletterUnsubscriptionEntity;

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

  /** The column types the newsletter changelog uses, spelled as it spells them */
  private static final Pattern      ALLOWED_TYPE         = Pattern.compile("BIGINT|INT|BOOLEAN|DATE|TIMESTAMP|LONGTEXT|VARCHAR\\(\\d+\\)");

  /** Raw SQL, whose column types no attribute check reads */
  private static final List<String> RAW_SQL_ELEMENTS     = List.of("sql", "sqlfile", "createprocedure");

  /** The one rewrite of the generated SQL the changelog makes, on each table it creates */
  private static final String       TABLE_CHARSET_APPEND = " ENGINE=INNODB CHARSET=utf8mb4 COLLATE utf8mb4_unicode_ci";

  private static final List<String> TABLES               = List.of("NEWSLETTER_NEWSLETTERS",
                                                                   "NEWSLETTER_AUDIENCE",
                                                                   "NEWSLETTER_MANAGING_SPACES",
                                                                   "NEWSLETTER_EMAILS",
                                                                   "NEWSLETTER_CAMPAIGNS",
                                                                   "NEWSLETTER_CAMPAIGN_AUDIENCE",
                                                                   "NEWSLETTER_CAMPAIGN_EMAILS",
                                                                   "NEWSLETTER_CAMPAIGN_FILES",
                                                                   "NEWSLETTER_CAMPAIGN_ITEMS",
                                                                   "NEWSLETTER_CAMPAIGN_LINK_READERS",
                                                                   "NEWSLETTER_DELIVERIES",
                                                                   "NEWSLETTER_CAMPAIGN_STATS",
                                                                   "NEWSLETTER_UNSUBSCRIPTIONS",
                                                                   "NEWSLETTER_PAGES",
                                                                   "NEWSLETTER_LIVE_SETTINGS",
                                                                   "NEWSLETTER_SITE");

  /** The site's row has a fixed key, so its table has no sequence */
  private static final List<String> SEQUENCES            = TABLES.stream()
                                                                 .filter(table -> !"NEWSLETTER_SITE".equals(table))
                                                                 .map(table -> "SEQ_" + table + "_ID")
                                                                 .toList();

  /** The first changeset of the newsletter's pages, sites and live settings */
  private static final String       FIRST_PAGES_CHANGESET = "1.0.0-exip-8.0.0.64-13";

  private static final List<String> PAGES_TABLES         = List.of("NEWSLETTER_PAGES", "NEWSLETTER_LIVE_SETTINGS", "NEWSLETTER_SITE");

  private static final List<String> PAGES_SEQUENCES      = List.of("SEQ_NEWSLETTER_PAGES_ID", "SEQ_NEWSLETTER_LIVE_SETTINGS_ID");

  private static final List<String> PAGES_COLUMNS        = List.of("PAGE_NAME",
                                                                   "NODE_ID",
                                                                   "TEMPLATE_ID",
                                                                   "DESIGN_VERSION",
                                                                   "DESIGN_LOCKED_BY",
                                                                   "DESIGN_LOCKED_AT",
                                                                   "DESIGN_OPENING",
                                                                   "DESIGN_DRAFTED_VERSION");

  /** The changesets the newsletter changelog holds */
  private static final int          CHANGESETS           = 42;

  /** The first changeset of the campaigns' sending */
  private static final String       FIRST_SENDING_CHANGESET = "1.0.0-exip-8.0.0.64-25";

  private static final List<String> SENDING_TABLES       = List.of("NEWSLETTER_CAMPAIGN_ITEMS",
                                                                   "NEWSLETTER_CAMPAIGN_LINK_READERS",
                                                                   "NEWSLETTER_DELIVERIES",
                                                                   "NEWSLETTER_CAMPAIGN_STATS",
                                                                   "NEWSLETTER_UNSUBSCRIPTIONS");

  private static final List<String> SENDING_COLUMNS      = List.of("RESOLVED_UNTIL", "RECIPIENTS_COUNT", "LAST_EMAIL_ID");

  /** The first changeset of the newsletters' schedule */
  private static final String       FIRST_SCHEDULE_CHANGESET = "1.0.0-exip-8.0.0.64-38";

  private static final List<String> SCHEDULE_COLUMNS     = List.of("SCHEDULE_FREQUENCY",
                                                                   "SCHEDULE_DAY",
                                                                   "SCHEDULE_TIME",
                                                                   "SCHEDULE_MODE",
                                                                   "NEXT_RUN",
                                                                   "NOTICED_RUN");

  private static final List<String> SCHEDULED_CAMPAIGN_COLUMNS = List.of("SCHEDULED_RUN", "SENDING_MODE");

  /** The first changeset of the warning a campaign keeps of what its Activity Lists list */
  private static final String       FIRST_WARNING_CHANGESET = "1.0.0-exip-8.0.0.64-41";

  /** The skip reasons the module holds none of: a campaign is sent whatever its Activity Lists list */
  private static final List<String> REASONS_NOT_HELD     = List.of("NOTHING_PUBLISHED", "NOTHING_OPEN", "LIST_CUT");

  /** A national type named in a condition, the one text a changeset may hold */
  private static final Pattern      NATIONAL_TYPE        = Pattern.compile("\\bN(VAR)?CHAR|\\bNCLOB|\\bNATIONAL\\b", Pattern.CASE_INSENSITIVE);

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
    assertEquals(CHANGESETS, count("SELECT COUNT(*) FROM DATABASECHANGELOG WHERE FILENAME = '" + NEWSLETTER_CHANGELOG + "'"));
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

  /**
   * The changesets of the newsletter's pages roll back alone to the schema
   * the earlier changesets made, each column they add to an existing table included,
   * which the whole changelog's rollback would drop with its table anyway.
   */
  @Test
  void testPagesChangesetsRollBackAloneAndApplyAgain() throws Exception {
    liquibase(MASTER_CHANGELOG).update(new Contexts(), new LabelExpression());

    liquibase(MASTER_CHANGELOG).rollback(changesetsSince(FIRST_PAGES_CHANGESET), new Contexts(), new LabelExpression());
    for (String table : PAGES_TABLES) {
      assertFalse(tableExists(table), table);
    }
    for (String sequence : PAGES_SEQUENCES) {
      assertFalse(sequenceExists(sequence), sequence);
    }
    assertTrue(tableExists("NEWSLETTER_NEWSLETTERS"));
    for (String column : PAGES_COLUMNS) {
      assertFalse(columnExists("NEWSLETTER_NEWSLETTERS", column), column);
    }

    liquibase(MASTER_CHANGELOG).update(new Contexts(), new LabelExpression());
    for (String column : PAGES_COLUMNS) {
      assertTrue(columnExists("NEWSLETTER_NEWSLETTERS", column), column);
    }
    for (String table : PAGES_TABLES) {
      assertTrue(tableExists(table), table);
    }
  }

  /** The changesets of the schedule roll back alone, on a database that holds a newsletter and a campaign */
  @Test
  void testScheduleChangesetsRollBackAloneAndApplyAgain() throws Exception {
    liquibase(MASTER_CHANGELOG).update(new Contexts(), new LabelExpression());
    assertScheduleSchema(true);
    insertNewsletter(1, "weekly-news");
    insertCampaign(1, "CAMPAIGN", "DATE '2026-12-14'", 1, "request-1");
    connection.commit();

    liquibase(MASTER_CHANGELOG).rollback(changesetsSince(FIRST_SCHEDULE_CHANGESET), new Contexts(), new LabelExpression());
    assertScheduleSchema(false);
    assertSendingSchema(true);
    assertEquals(1, count("SELECT COUNT(*) FROM NEWSLETTER_NEWSLETTERS"));
    assertEquals(1, count("SELECT COUNT(*) FROM NEWSLETTER_CAMPAIGNS"));

    liquibase(MASTER_CHANGELOG).update(new Contexts(), new LabelExpression());
    assertScheduleSchema(true);
  }

  /**
   * The warning's changesets roll back alone, on a database that holds
   * campaigns. Applied again, they keep as one that could not be sent each
   * campaign skipped for a reason the module holds none of, each of the
   * three, and change the reason of no other row.
   */
  @Test
  void testWarningChangesetsRollBackAloneAndKeepAsFailedTheReasonsNotHeld() throws Exception {
    liquibase(MASTER_CHANGELOG).update(new Contexts(), new LabelExpression());
    assertTrue(columnExists("NEWSLETTER_CAMPAIGNS", "CONTENT_WARNING"));
    insertNewsletter(1, "weekly-news");
    insertCampaign(1, "CAMPAIGN", "DATE '2026-12-14'", 1, "request-1");
    connection.commit();

    liquibase(MASTER_CHANGELOG).rollback(changesetsSince(FIRST_WARNING_CHANGESET), new Contexts(), new LabelExpression());
    assertFalse(columnExists("NEWSLETTER_CAMPAIGNS", "CONTENT_WARNING"));
    assertScheduleSchema(true);
    assertEquals(1, count("SELECT COUNT(*) FROM NEWSLETTER_CAMPAIGNS"));

    for (int i = 0; i < REASONS_NOT_HELD.size(); i++) {
      insertCampaign(2 + i, "CAMPAIGN", "DATE '2026-12-14'", 2 + i, "request-" + (2 + i));
      execute("UPDATE NEWSLETTER_CAMPAIGNS SET STATUS = 'SKIPPED', SKIP_REASON = '" + REASONS_NOT_HELD.get(i) + "' WHERE ID = " + (2 + i));
    }
    insertCampaign(9, "CAMPAIGN", "DATE '2026-12-14'", 9, "request-9");
    execute("UPDATE NEWSLETTER_CAMPAIGNS SET STATUS = 'SKIPPED', SKIP_REASON = 'FAILED' WHERE ID = 9");
    connection.commit();

    liquibase(MASTER_CHANGELOG).update(new Contexts(), new LabelExpression());
    assertTrue(columnExists("NEWSLETTER_CAMPAIGNS", "CONTENT_WARNING"));
    assertEquals(5, count("SELECT COUNT(*) FROM NEWSLETTER_CAMPAIGNS"));
    for (int i = 0; i < REASONS_NOT_HELD.size(); i++) {
      assertEquals(1, count("SELECT COUNT(*) FROM NEWSLETTER_CAMPAIGNS WHERE ID = " + (2 + i) + " AND STATUS = 'SKIPPED' AND SKIP_REASON = 'FAILED'"),
                   REASONS_NOT_HELD.get(i));
    }
    assertEquals(1, count("SELECT COUNT(*) FROM NEWSLETTER_CAMPAIGNS WHERE ID = 9 AND SKIP_REASON = 'FAILED'"));
    assertEquals(1, count("SELECT COUNT(*) FROM NEWSLETTER_CAMPAIGNS WHERE ID = 1 AND STATUS = 'PREPARING' AND SKIP_REASON IS NULL"));
    assertEquals(5, count("SELECT COUNT(*) FROM NEWSLETTER_CAMPAIGNS WHERE CONTENT_WARNING IS NULL"));
  }

  /** The changesets of the sending roll back alone, on a database that holds a campaign */
  @Test
  void testSendingChangesetsRollBackAloneAndApplyAgain() throws Exception {
    liquibase(MASTER_CHANGELOG).update(new Contexts(), new LabelExpression());
    insertNewsletter(1, "weekly-news");
    insertCampaign(1, "CAMPAIGN", "DATE '2026-12-14'", 1, "request-1");
    connection.commit();

    liquibase(MASTER_CHANGELOG).rollback(changesetsSince(FIRST_SENDING_CHANGESET), new Contexts(), new LabelExpression());
    assertSendingSchema(false);
    assertEquals(1, count("SELECT COUNT(*) FROM NEWSLETTER_CAMPAIGNS"));

    liquibase(MASTER_CHANGELOG).update(new Contexts(), new LabelExpression());
    assertSendingSchema(true);
  }

  @Test
  void testEngineRefusesARecipientAnItemAReaderAndACounterTwiceInOneCampaign() throws Exception {
    liquibase(MASTER_CHANGELOG).update(new Contexts(), new LabelExpression());
    insertNewsletter(1, "weekly-news");
    insertCampaign(1, "CAMPAIGN", "DATE '2026-12-14'", 1, "request-1");
    String delivery = "INSERT INTO NEWSLETTER_DELIVERIES (ID, CAMPAIGN_ID, RECIPIENT_TYPE, RECIPIENT_ID, STATUS) VALUES (%s, %s, '%s', 5, 'PENDING')";
    execute(delivery.formatted(1, 1, "USER"));
    execute(delivery.formatted(2, 1, "EMAIL"));
    assertRefused("UK_NEWSLETTER_DELIVERIES_RECIPIENT", () -> execute(delivery.formatted(3, 1, "USER")));
    assertRefused("FK_NEWSLETTER_DELIVERIES_CAMPAIGN", () -> execute(delivery.formatted(4, 99, "USER")));

    String item = "INSERT INTO NEWSLETTER_CAMPAIGN_ITEMS (ID, CAMPAIGN_ID, OBJECT_TYPE, OBJECT_ID, ACCESS_RANK) VALUES (%s, %s, 'news', '7', 0)";
    execute(item.formatted(1, 1));
    assertRefused("UK_NEWSLETTER_CAMPAIGN_ITEMS_OBJECT", () -> execute(item.formatted(2, 1)));
    assertRefused("FK_NEWSLETTER_CAMPAIGN_ITEMS_CAMPAIGN", () -> execute(item.formatted(3, 99)));

    String reader = "INSERT INTO NEWSLETTER_CAMPAIGN_LINK_READERS (ID, CAMPAIGN_ID, OBJECT_TYPE, OBJECT_ID, READER_KIND, READER) VALUES (%s, %s, 'notes', '7', 'GROUP', '%s')";
    execute(reader.formatted(1, 1, "/spaces/a"));
    execute(reader.formatted(2, 1, "/spaces/b"));
    assertRefused("UK_NEWSLETTER_CAMPAIGN_LINK_READERS", () -> execute(reader.formatted(3, 1, "/spaces/a")));
    assertRefused("FK_NEWSLETTER_CAMPAIGN_LINK_READERS_CAMPAIGN", () -> execute(reader.formatted(4, 99, "/spaces/a")));

    String stat = "INSERT INTO NEWSLETTER_CAMPAIGN_STATS (ID, CAMPAIGN_ID, STAT_KEY) VALUES (%s, %s, 'RECEIVED')";
    execute(stat.formatted(1, 1));
    assertRefused("UK_NEWSLETTER_CAMPAIGN_STATS_KEY", () -> execute(stat.formatted(2, 1)));
    assertRefused("FK_NEWSLETTER_CAMPAIGN_STATS_CAMPAIGN", () -> execute(stat.formatted(3, 99)));
  }

  @Test
  void testTablesHoldEveryColumnTheEntitiesMap() throws Exception {
    liquibase(MASTER_CHANGELOG).update(new Contexts(), new LabelExpression());

    Map<Class<?>, Integer> mappedColumns = new java.util.HashMap<>(Map.of(NewsletterEntity.class, 26,
                                                  NewsletterAudienceEntity.class, 4,
                                                  NewsletterManagingSpaceEntity.class, 3,
                                                  NewsletterEmailEntity.class, 5,
                                                  NewsletterCampaignEntity.class, 23,
                                                  NewsletterCampaignAudienceEntity.class, 4,
                                                  NewsletterPageEntity.class, 5,
                                                  NewsletterLiveSettingEntity.class, 4,
                                                  NewsletterSiteEntity.class, 2));
    mappedColumns.put(NewsletterCampaignEmailEntity.class, 4);
    mappedColumns.put(NewsletterCampaignFileEntity.class, 4);
    mappedColumns.put(NewsletterCampaignItemEntity.class, 10);
    mappedColumns.put(NewsletterCampaignLinkReaderEntity.class, 6);
    mappedColumns.put(NewsletterDeliveryEntity.class, 9);
    mappedColumns.put(NewsletterCampaignStatEntity.class, 4);
    mappedColumns.put(NewsletterUnsubscriptionEntity.class, 5);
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
   * cannot see it. The changelog is read as Liquibase reads it, element by
   * local name: every attribute whose name ends in Type holds a type the
   * module uses; no changeset holds raw SQL, as an element or as an element's
   * own text (a rollback's), but for the condition of an update, which names
   * no national type; and a changeset rewrites its generated SQL only
   * when it creates a table, by one MySQL append of the table's engine and
   * utf8mb4 charset that names no context, label or other condition. A changeset needing another type,
   * raw SQL or another rewrite changes this test knowingly.
   */
  @Test
  void testChangelogDeclaresOnlyTheTypesTheModuleUses() throws Exception {
    Document document;
    try (InputStream changelog = getClass().getClassLoader().getResourceAsStream(NEWSLETTER_CHANGELOG)) {
      DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
      factory.setNamespaceAware(true);
      document = factory.newDocumentBuilder().parse(changelog);
    }
    List<Element> changeSets = elements(document.getDocumentElement(), "changeSet");
    assertEquals(CHANGESETS, changeSets.size());
    int declaredTypes = 0;
    for (Element changeSet : changeSets) {
      String id = changeSet.getAttribute("id");
      for (Element element : elements(changeSet, null)) {
        NamedNodeMap attributes = element.getAttributes();
        for (int i = 0; i < attributes.getLength(); i++) {
          Node attribute = attributes.item(i);
          if (localName(attribute).toLowerCase().endsWith("type")) {
            declaredTypes++;
            assertTrue(ALLOWED_TYPE.matcher(attribute.getNodeValue()).matches(),
                       id + ": type outside the module's own: " + localName(attribute) + "=" + attribute.getNodeValue());
          }
        }
        assertFalse(RAW_SQL_ELEMENTS.contains(localName(element).toLowerCase()), id + ": raw SQL <" + localName(element) + ">");
        if ("where".equalsIgnoreCase(localName(element))) {
          assertFalse(NATIONAL_TYPE.matcher(ownText(element)).find(), id + ": a national type in the condition " + ownText(element));
        } else {
          assertTrue(ownText(element).isBlank(), id + ": raw SQL as the text of <" + localName(element) + ">");
        }
      }
      List<Element> rewrites = elements(changeSet, "modifySql");
      if (elements(changeSet, "createTable").isEmpty()) {
        assertTrue(rewrites.isEmpty(), id + ": a rewrite of the generated SQL in a changeset creating no table");
      } else {
        assertEquals(1, rewrites.size(), id + ": one rewrite on the table it creates");
        Element rewrite = rewrites.get(0);
        assertEquals(1, rewrite.getAttributes().getLength(), id + ": the rewrite names its engine and nothing else, so it always applies there");
        assertEquals("mysql", rewrite.getAttribute("dbms"), id);
        List<Element> visitors = elements(rewrite, null);
        assertEquals(1, visitors.size(), id + ": the rewrite holds the charset append alone");
        assertEquals("append", localName(visitors.get(0)), id);
        assertEquals(TABLE_CHARSET_APPEND, visitors.get(0).getAttribute("value"), id);
      }
    }
    assertTrue(declaredTypes > 0);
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
  void testEngineRefusesAPageTwiceAndASettingTwiceAmongLiveNames() throws Exception {
    liquibase(MASTER_CHANGELOG).update(new Contexts(), new LabelExpression());
    insertNewsletter(1, "weekly-news");
    insertNewsletter(2, "monthly-news");
    execute("INSERT INTO NEWSLETTER_PAGES (ID, NEWSLETTER_ID, PAGE_NAME, STATE, SINCE) VALUES (1, 1, 'nl1_a', 'CURRENT', CURRENT_TIMESTAMP)");
    execute("INSERT INTO NEWSLETTER_LIVE_SETTINGS (ID, NEWSLETTER_ID, SETTING_TYPE, SETTING_NAME) VALUES (1, 1, 'notePage', 'Untitled-1')");
    execute("INSERT INTO NEWSLETTER_LIVE_SETTINGS (ID, NEWSLETTER_ID, SETTING_TYPE, SETTING_NAME) VALUES (2, 1, 'imagePortlet', 'Untitled-1')");

    assertRefused("UK_NEWSLETTER_PAGES_PAGE",
                  () -> execute("INSERT INTO NEWSLETTER_PAGES (ID, NEWSLETTER_ID, PAGE_NAME, STATE, SINCE) VALUES (2, 2, 'nl1_a', 'PENDING', CURRENT_TIMESTAMP)"));
    assertRefused("UK_NEWSLETTER_LIVE_SETTINGS",
                  () -> execute("INSERT INTO NEWSLETTER_LIVE_SETTINGS (ID, NEWSLETTER_ID, SETTING_TYPE, SETTING_NAME) VALUES (3, 2, 'notePage', 'Untitled-1')"));
  }

  @Test
  void testEngineRefusesASecondSiteRowAndANewsletterWithoutDesignVersion() throws Exception {
    liquibase(MASTER_CHANGELOG).update(new Contexts(), new LabelExpression());
    execute("INSERT INTO NEWSLETTER_SITE (ID, NAME) VALUES (1, 'newsletters')");
    insertNewsletter(1, "weekly-news");

    assertRefused("PK_NEWSLETTER_SITE", () -> execute("INSERT INTO NEWSLETTER_SITE (ID, NAME) VALUES (1, 'newsletters-1')"));
    assertRefused("UK_NEWSLETTER_SITE_NAME", () -> execute("INSERT INTO NEWSLETTER_SITE (ID, NAME) VALUES (2, 'newsletters')"));
    assertEquals(0, count("SELECT DESIGN_VERSION FROM NEWSLETTER_NEWSLETTERS WHERE ID = 1"));
    assertRefused("DESIGN_VERSION", () -> execute("UPDATE NEWSLETTER_NEWSLETTERS SET DESIGN_VERSION = NULL WHERE ID = 1"));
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
    assertRefused("FK_NEWSLETTER_PAGES_NEWSLETTER",
                  () -> execute("INSERT INTO NEWSLETTER_PAGES (ID, NEWSLETTER_ID, PAGE_NAME, STATE, SINCE) VALUES (1, 99, 'nl99_a', 'PENDING', CURRENT_TIMESTAMP)"));
    assertRefused("FK_NEWSLETTER_LIVE_SETTINGS_NEWSLETTER",
                  () -> execute("INSERT INTO NEWSLETTER_LIVE_SETTINGS (ID, NEWSLETTER_ID, SETTING_TYPE, SETTING_NAME) VALUES (1, 99, 'notePage', 'n')"));
  }

  private void assertNewsletterSchema(boolean present) throws SQLException {
    for (String table : TABLES) {
      assertEquals(present, tableExists(table), table);
    }
    for (String sequence : SEQUENCES) {
      assertEquals(present, sequenceExists(sequence), sequence);
    }
  }

  private void assertScheduleSchema(boolean present) throws SQLException {
    for (String column : SCHEDULE_COLUMNS) {
      assertEquals(present, columnExists("NEWSLETTER_NEWSLETTERS", column), column);
    }
    for (String column : SCHEDULED_CAMPAIGN_COLUMNS) {
      assertEquals(present, columnExists("NEWSLETTER_CAMPAIGNS", column), column);
    }
    assertEquals(present,
                 count("SELECT COUNT(*) FROM INFORMATION_SCHEMA.SYSTEM_INDEXINFO WHERE INDEX_NAME = 'IDX_NEWSLETTER_NEWSLETTERS_NEXT_RUN'") > 0,
                 "IDX_NEWSLETTER_NEWSLETTERS_NEXT_RUN");
  }

  private void assertSendingSchema(boolean present) throws SQLException {
    for (String table : SENDING_TABLES) {
      assertEquals(present, tableExists(table), table);
      assertEquals(present, sequenceExists("SEQ_" + table + "_ID"), table);
    }
    for (String column : SENDING_COLUMNS) {
      assertEquals(present, columnExists("NEWSLETTER_CAMPAIGNS", column), column);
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

  private boolean columnExists(String table, String column) throws SQLException {
    try (ResultSet rows = connection.getMetaData().getColumns(null, null, table, column)) {
      return rows.next();
    }
  }

  private boolean sequenceExists(String sequence) throws SQLException {
    return count("SELECT COUNT(*) FROM INFORMATION_SCHEMA.SEQUENCES WHERE SEQUENCE_NAME = '" + sequence + "'") > 0;
  }

  /**
   * @return the descendant elements of the parent, all of them or those of
   *         the given local name, whatever their namespace prefix
   */
  private List<Element> elements(Element parent, String localName) {
    NodeList nodes = parent.getElementsByTagNameNS("*", localName == null ? "*" : localName);
    List<Element> elements = new ArrayList<>();
    for (int i = 0; i < nodes.getLength(); i++) {
      elements.add((Element) nodes.item(i));
    }
    return elements;
  }

  /**
   * @return the text the element holds directly, which Liquibase runs as raw
   *         SQL in a rollback
   */
  private String ownText(Element element) {
    StringBuilder text = new StringBuilder();
    NodeList children = element.getChildNodes();
    for (int i = 0; i < children.getLength(); i++) {
      Node child = children.item(i);
      if (child.getNodeType() == Node.TEXT_NODE || child.getNodeType() == Node.CDATA_SECTION_NODE) {
        text.append(child.getNodeValue());
      }
    }
    return text.toString();
  }

  private String localName(Node node) {
    return node.getLocalName() == null ? node.getNodeName() : node.getLocalName();
  }

  @FunctionalInterface
  private interface SqlStatement {
    void run() throws SQLException;
  }

}
