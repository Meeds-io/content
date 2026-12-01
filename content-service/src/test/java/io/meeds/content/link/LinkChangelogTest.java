/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */
package io.meeds.content.link;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import org.junit.Test;

import liquibase.Liquibase;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;

/**
 * Runs the changelog through the real Liquibase engine over lists stored
 * before the looks: it adds nullable columns only, and rewrites no row
 */
public class LinkChangelogTest {

  private static final String       CHANGELOG    = "db/changelog/links-rdbms.db.changelog-1.0.0.xml";

  private static final String       FIRST_LOOK_CHANGESET = "1.0.0-exo-97589-01";

  private static final List<String> LOOK_COLUMNS = List.of("RADIUS",
                                                           "ITEM_STYLE",
                                                           "ITEM_BORDER",
                                                           "LINK_COLORS",
                                                           "COLOR",
                                                           "NAME_POSITION",
                                                           "HOVER_EFFECT",
                                                           "LIST_IN_ROW");

  @Test
  public void testListsStoredBeforeTheLooksAreNotRewritten() throws Exception {
    try (Connection connection = DriverManager.getConnection("jdbc:hsqldb:mem:links-changelog;shutdown=true", "SA", "")) {
      Database database = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(connection));
      Liquibase liquibase = new Liquibase(CHANGELOG, new ClassLoaderResourceAccessor(), database);
      liquibase.update((String) null);
      liquibase.rollback(changesetsSince(connection, FIRST_LOOK_CHANGESET), (String) null);
      for (String column : LOOK_COLUMNS) {
        assertFalse(column, columnExists(connection, "SOC_LINK_SETTINGS", column));
      }
      assertFalse(columnExists(connection, "SOC_LINKS", "COLOR"));
      try (Statement statement = connection.createStatement()) {
        for (int type = 0; type < 3; type++) {
          statement.executeUpdate("INSERT INTO SOC_LINK_SETTINGS (LINK_SETTING_ID, NAME, PAGE_REFERENCE, TYPE) VALUES (" +
              (type + 1) + ", 'list" + type + "', 'page', " + type + ")");
        }
        statement.executeUpdate("INSERT INTO SOC_LINKS (LINK_ID, LINK_SETTING_ID, URL) SELECT LINK_SETTING_ID, LINK_SETTING_ID, '/link' FROM SOC_LINK_SETTINGS");
        statement.executeUpdate("INSERT INTO SOC_LINK_SETTINGS (LINK_SETTING_ID, NAME, PAGE_REFERENCE, TYPE) VALUES (10, 'never set up', 'page', 0)");
      }

      liquibase.update((String) null);

      for (String column : LOOK_COLUMNS) {
        assertNullableWithoutDefault(connection, "SOC_LINK_SETTINGS", column);
      }
      assertNullableWithoutDefault(connection, "SOC_LINKS", "COLOR");
      try (Statement statement = connection.createStatement();
          ResultSet setting = statement.executeQuery("SELECT * FROM SOC_LINK_SETTINGS ORDER BY LINK_SETTING_ID")) {
        for (int index = 0; index < 4; index++) {
          assertTrue(setting.next());
          assertEquals(index < 3 ? index : 0, setting.getInt("TYPE"));
          for (String column : LOOK_COLUMNS) {
            assertNull(column, setting.getObject(column));
          }
        }
        assertFalse(setting.next());
      }
      try (Statement statement = connection.createStatement();
          ResultSet link = statement.executeQuery("SELECT COLOR FROM SOC_LINKS")) {
        assertTrue(link.next());
        assertNull(link.getString("COLOR"));
      }
    }
  }

  private void assertNullableWithoutDefault(Connection connection, String table, String column) throws SQLException {
    try (ResultSet columns = connection.getMetaData().getColumns(null, null, table, column)) {
      assertTrue(column, columns.next());
      assertEquals(column, DatabaseMetaData.columnNullable, columns.getInt("NULLABLE"));
      assertNull(column, columns.getString("COLUMN_DEF"));
    }
  }

  /** The changesets run since a given one, included: those of later changes come after the looks. */
  private int changesetsSince(Connection connection, String firstId) throws SQLException {
    try (Statement statement = connection.createStatement();
        ResultSet rows = statement.executeQuery("SELECT COUNT(*) FROM DATABASECHANGELOG WHERE ORDEREXECUTED >= "
            + "(SELECT ORDEREXECUTED FROM DATABASECHANGELOG WHERE ID = '" + firstId + "')")) {
      assertTrue(rows.next());
      return rows.getInt(1);
    }
  }

  private boolean columnExists(Connection connection, String table, String column) throws SQLException {
    try (ResultSet columns = connection.getMetaData().getColumns(null, null, table, column)) {
      return columns.next();
    }
  }

}
