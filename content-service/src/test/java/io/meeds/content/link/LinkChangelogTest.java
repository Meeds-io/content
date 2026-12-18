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
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import org.junit.Test;

import io.meeds.content.link.constant.LinkDisplayType;
import io.meeds.content.link.constant.LinkHoverEffect;
import io.meeds.content.link.constant.LinkNamePosition;
import io.meeds.content.link.constant.LinkStyle;
import io.meeds.content.link.model.LinkSetting;
import io.meeds.content.link.utils.LinkStyleUtils;

import liquibase.Liquibase;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;

/**
 * Runs the changelog through the real Liquibase engine, over lists of each
 * display and a link stored before the styles: they keep the look they had
 */
public class LinkChangelogTest {

  private static final String CHANGELOG = "db/changelog/links-rdbms.db.changelog-1.0.0.xml";

  @Test
  public void testListsStoredBeforeTheStylesKeepTheirLook() throws Exception {
    try (Connection connection = DriverManager.getConnection("jdbc:hsqldb:mem:links-changelog;shutdown=true", "SA", "")) {
      Database database = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(connection));
      Liquibase liquibase = new Liquibase(CHANGELOG, new ClassLoaderResourceAccessor(), database);
      liquibase.update((String) null);
      liquibase.rollback(6, (String) null);
      assertFalse(columnExists(connection, "SOC_LINK_SETTINGS", "RADIUS"));
      assertFalse(columnExists(connection, "SOC_LINK_SETTINGS", "ITEM_STYLE"));
      assertFalse(columnExists(connection, "SOC_LINK_SETTINGS", "HOVER_EFFECT"));
      assertFalse(columnExists(connection, "SOC_LINK_SETTINGS", "LIST_IN_ROW"));
      assertFalse(columnExists(connection, "SOC_LINKS", "COLOR"));
      try (Statement statement = connection.createStatement()) {
        for (LinkDisplayType type : LinkDisplayType.values()) {
          statement.executeUpdate("INSERT INTO SOC_LINK_SETTINGS (LINK_SETTING_ID, NAME, PAGE_REFERENCE, TYPE) VALUES (" +
              (type.ordinal() + 1) + ", '" + type + "', 'page', " + type.ordinal() + ")");
        }
        statement.executeUpdate("INSERT INTO SOC_LINKS (LINK_ID, LINK_SETTING_ID, URL) SELECT LINK_SETTING_ID, LINK_SETTING_ID, '/link' FROM SOC_LINK_SETTINGS");
        statement.executeUpdate("INSERT INTO SOC_LINK_SETTINGS (LINK_SETTING_ID, NAME, PAGE_REFERENCE, TYPE) VALUES (10, 'never set up', 'page', 0)");
      }

      liquibase.update((String) null);

      assertTrue(columnExists(connection, "SOC_LINK_SETTINGS", "RADIUS"));
      try (Statement statement = connection.createStatement();
          ResultSet setting = statement.executeQuery("SELECT * FROM SOC_LINK_SETTINGS ORDER BY LINK_SETTING_ID")) {
        for (LinkDisplayType type : LinkDisplayType.values()) {
          boolean row = type == LinkDisplayType.ROW;
          assertTrue(setting.next());
          assertEquals(type.name(), setting.getString("NAME"));
          assertFalse(setting.getBoolean("COMPACT_CARDS"));
          assertFalse(setting.wasNull());
          assertEquals("4", setting.getString("RADIUS"));
          assertEquals((type == LinkDisplayType.CARD ? LinkStyle.FILLED : LinkStyle.NONE).ordinal(), setting.getInt("ITEM_STYLE"));
          assertFalse(setting.wasNull());
          assertFalse(setting.getBoolean("ITEM_BORDER"));
          assertEquals((type == LinkDisplayType.CARD ? LinkHoverEffect.LIFT : LinkHoverEffect.NONE).ordinal(), setting.getInt("HOVER_EFFECT"));
          assertFalse(setting.wasNull());
          assertEquals(row, setting.getBoolean("LINK_COLORS"));
          assertNull(setting.getString("COLOR"));
          assertEquals(LinkNamePosition.INSIDE.ordinal(), setting.getInt("NAME_POSITION"));
          assertFalse(setting.wasNull());
          assertTrue(setting.getBoolean("LIST_IN_ROW"));
        }
        assertTrue(setting.next());
        assertEquals("never set up", setting.getString("NAME"));
        LinkSetting newList = LinkStyleUtils.newLinkSetting();
        assertEquals(newList.getType().ordinal(), setting.getInt("TYPE"));
        assertEquals(newList.isCompact(), setting.getBoolean("COMPACT_CARDS"));
        assertEquals(newList.getRadius(), setting.getString("RADIUS"));
        assertEquals(newList.getStyle().ordinal(), setting.getInt("ITEM_STYLE"));
        assertEquals(newList.isBorder(), setting.getBoolean("ITEM_BORDER"));
        assertEquals(newList.isLinkColors(), setting.getBoolean("LINK_COLORS"));
        assertEquals(newList.getColor(), setting.getString("COLOR"));
        assertEquals(newList.getNamePosition().ordinal(), setting.getInt("NAME_POSITION"));
        assertEquals(newList.getHoverEffect().ordinal(), setting.getInt("HOVER_EFFECT"));
        assertEquals(newList.getIconSize(), setting.getInt("ICON_SIZE"));
        assertEquals(newList.isShowIcon(), setting.getBoolean("SHOW_ICON"));
        assertEquals(newList.isShowName(), setting.getBoolean("SHOW_NAME"));
        assertEquals(newList.isShowDescription(), setting.getBoolean("SHOW_DESCRIPTION"));
        assertEquals(newList.getHAlign().ordinal(), setting.getInt("H_ALIGN"));
        assertEquals(newList.getVAlign().ordinal(), setting.getInt("V_ALIGN"));
        assertEquals(newList.isListInRow(), setting.getBoolean("LIST_IN_ROW"));
      }
      try (Statement statement = connection.createStatement();
          ResultSet link = statement.executeQuery("SELECT COLOR FROM SOC_LINKS")) {
        assertTrue(link.next());
        assertNull(link.getString("COLOR"));
      }
    }
  }

  private boolean columnExists(Connection connection, String table, String column) throws SQLException {
    try (ResultSet columns = connection.getMetaData().getColumns(null, null, table, column)) {
      return columns.next();
    }
  }

}
