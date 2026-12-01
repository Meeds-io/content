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
package io.meeds.content.block.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.meeds.content.block.entity.ContentBlockEntity;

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
 * Runs content's changelog on HSQLDB: the blocks table and its sequence
 * apply, roll back and apply again, the table holds every column the entity
 * maps, and the engine refuses two blocks of the same name. The other
 * engines are not run here.
 */
class ContentBlockChangelogTest {

  private static final String CHANGELOG       = "db/changelog/links-rdbms.db.changelog-1.0.0.xml";

  private static final String TABLE           = "CONTENT_BLOCKS";

  private static final String SEQUENCE        = "SEQ_CONTENT_BLOCKS_ID";

  private static final String FIRST_CHANGESET = "1.0.0-exip-7.3.0.57-01";

  private Connection          connection;

  @BeforeEach
  void openDatabase() throws SQLException {
    connection = DriverManager.getConnection("jdbc:hsqldb:mem:content-blocks-changelog-" + System.nanoTime(), "sa", "");
  }

  @AfterEach
  void dropDatabase() throws SQLException {
    try (Statement statement = connection.createStatement()) {
      statement.execute("SHUTDOWN");
    }
    connection.close();
  }

  @Test
  void testChangelogRollsBackAndAppliesAgain() throws Exception {
    liquibase().update(new Contexts(), new LabelExpression());
    assertTrue(tableExists(TABLE));
    assertTrue(sequenceExists());

    liquibase().rollback(changesetsSince(FIRST_CHANGESET), new Contexts(), new LabelExpression());
    assertFalse(tableExists(TABLE));
    assertFalse(sequenceExists());
    assertTrue(tableExists("SOC_LINK_SETTINGS"));

    liquibase().update(new Contexts(), new LabelExpression());
    assertTrue(tableExists(TABLE));
    assertTrue(sequenceExists());
  }

  @Test
  void testTableHoldsEveryColumnTheEntityMaps() throws Exception {
    liquibase().update(new Contexts(), new LabelExpression());

    assertEquals(TABLE, ContentBlockEntity.class.getAnnotation(Table.class).name());
    int mapped = 0;
    for (Field field : ContentBlockEntity.class.getDeclaredFields()) {
      Column column = field.getAnnotation(Column.class);
      if (column != null) {
        mapped++;
        try (ResultSet rows = connection.getMetaData().getColumns(null, null, TABLE, column.name())) {
          assertTrue(rows.next(), "column " + column.name());
        }
      }
    }
    assertEquals(8, mapped);
  }

  @Test
  void testEngineRefusesTwoBlocksOfTheSameName() throws Exception {
    liquibase().update(new Contexts(), new LabelExpression());
    insert(1, "changelogBlock");
    insert(2, "changelogOtherBlock");

    SQLException refused = assertThrows(SQLException.class, () -> insert(3, "changelogBlock"));
    assertTrue(refused.getMessage().toUpperCase().contains("UK_CONTENT_BLOCKS_NAME"), refused.getMessage());
  }

  private Liquibase liquibase() throws Exception {
    Database database = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(connection));
    return new Liquibase(CHANGELOG, new ClassLoaderResourceAccessor(), database);
  }

  /**
   * @return how many changesets ran from the given one to the end of the
   *         changelog: later deliveries add theirs after it
   */
  private int changesetsSince(String firstId) throws SQLException {
    try (Statement statement = connection.createStatement();
        ResultSet rows = statement.executeQuery("SELECT COUNT(*) FROM DATABASECHANGELOG WHERE ORDEREXECUTED >= "
            + "(SELECT ORDEREXECUTED FROM DATABASECHANGELOG WHERE ID = '" + firstId + "')")) {
      rows.next();
      return rows.getInt(1);
    }
  }

  private void insert(long id, String name) throws SQLException {
    try (Statement statement = connection.createStatement()) {
      statement.executeUpdate("INSERT INTO " + TABLE + " (ID, NAME, TYPE, SCOPE, SETTINGS, LAST_MODIFIED) VALUES (" + id + ", '" + name
          + "', 'button', 'PAGE', '{}', CURRENT_TIMESTAMP)");
    }
  }

  private boolean tableExists(String table) throws SQLException {
    try (ResultSet rows = connection.getMetaData().getTables(null, null, table, null)) {
      return rows.next();
    }
  }

  private boolean sequenceExists() throws SQLException {
    try (Statement statement = connection.createStatement();
        ResultSet rows = statement.executeQuery("SELECT COUNT(*) FROM INFORMATION_SCHEMA.SEQUENCES WHERE SEQUENCE_NAME = '" + SEQUENCE
            + "'")) {
      rows.next();
      return rows.getInt(1) > 0;
    }
  }

}
