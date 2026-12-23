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
package io.meeds.content.link.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import io.meeds.content.link.constant.LinkAlignType;
import io.meeds.content.link.constant.LinkDisplayType;
import io.meeds.content.link.constant.LinkHoverEffect;
import io.meeds.content.link.constant.LinkNamePosition;
import io.meeds.content.link.constant.LinkStyle;
import io.meeds.content.link.model.LinkSetting;

public class LinkStyleUtilsTest {

  @Test
  public void shouldReadCardsSavedBeforeTheLooksAsTheyWere() {
    LinkSetting setting = savedBefore(LinkDisplayType.CARD);
    LinkStyleUtils.resolveLook(setting, true);
    assertEquals(LinkDisplayType.CARD, setting.getType());
    assertEquals(LinkStyle.FILLED, setting.getStyle());
    assertEquals(LinkStyleUtils.NO_FILL_COLOR, setting.getColor());
    assertFalse(setting.getLinkColors());
    assertTrue(setting.getBorder());
    assertEquals(LinkStyleUtils.DEFAULT_RADIUS, setting.getRadius());
    assertEquals(LinkNamePosition.INSIDE, setting.getNamePosition());
    assertEquals(LinkHoverEffect.LIFT, setting.getHoverEffect());
    assertTrue(setting.getListInRow());
    assertEquals(34, setting.getIconSize());
  }

  @Test
  public void shouldReadAColumnSavedBeforeTheLooksAsItWas() {
    LinkSetting setting = savedBefore(LinkDisplayType.COLUMN);
    LinkStyleUtils.resolveLook(setting, true);
    assertEquals(LinkStyle.FILLED, setting.getStyle());
    assertEquals(LinkStyleUtils.NO_FILL_COLOR, setting.getColor());
    assertFalse(setting.getLinkColors());
    assertFalse(setting.getBorder());
    assertEquals(LinkHoverEffect.NONE, setting.getHoverEffect());
  }

  @Test
  public void shouldReadARowSavedBeforeTheLooksAsItWas() {
    LinkSetting setting = savedBefore(LinkDisplayType.ROW);
    LinkStyleUtils.resolveLook(setting, true);
    assertEquals(LinkDisplayType.ROW, setting.getType());
    assertEquals(LinkStyle.NONE, setting.getStyle());
    assertEquals(LinkStyleUtils.NO_FILL_COLOR, setting.getColor());
    assertTrue(setting.getLinkColors());
    assertFalse(setting.getBorder());
    assertEquals(LinkStyleUtils.DEFAULT_RADIUS, setting.getRadius());
    assertEquals(LinkHoverEffect.NONE, setting.getHoverEffect());
    assertTrue(setting.getListInRow());
  }

  @Test
  public void shouldOpenAListSavedBeforeTheLooksWithNoLinkAsANewList() {
    LinkSetting setting = savedBefore(LinkDisplayType.ROW);
    LinkStyleUtils.resolveLook(setting, false);
    LinkSetting newList = LinkStyleUtils.newLinkSetting();
    assertEquals(LinkDisplayType.CARD, setting.getType());
    assertEquals(newList.getStyle(), setting.getStyle());
    assertEquals(newList.getRadius(), setting.getRadius());
    assertEquals(newList.getBorder(), setting.getBorder());
    assertEquals(newList.getLinkColors(), setting.getLinkColors());
    assertNull(setting.getColor());
    assertEquals(newList.getHoverEffect(), setting.getHoverEffect());
    assertEquals(newList.getNamePosition(), setting.getNamePosition());
    assertEquals(newList.getIconSize(), setting.getIconSize());
    assertEquals(newList.getHAlign(), setting.getHAlign());
    assertEquals(newList.getVAlign(), setting.getVAlign());
  }

  @Test
  public void shouldKeepTheBrandingColorOfAListSavedSinceTheLooks() {
    LinkSetting setting = LinkStyleUtils.newLinkSetting();
    LinkStyleUtils.resolveLook(setting, false);
    assertNull(setting.getColor());
    assertEquals(LinkHoverEffect.SHINE, setting.getHoverEffect());
    assertEquals(LinkStyleUtils.NEW_LIST_RADIUS, setting.getRadius());
  }

  @Test
  public void shouldReadAnInvalidValueAsUnset() {
    LinkSetting setting = LinkStyleUtils.newLinkSetting();
    setting.setColor("red");
    setting.setRadius("1000");
    setting.setIconSize(500);
    LinkStyleUtils.resolveLook(setting, true);
    assertNull(setting.getColor());
    assertEquals(LinkStyleUtils.DEFAULT_RADIUS, setting.getRadius());
    assertEquals(0, setting.getIconSize());
  }

  @Test
  public void shouldPickALayoutWithoutTheFillOfAListSavedBeforeTheLooks() {
    LinkSetting setting = savedBefore(LinkDisplayType.ROW);
    LinkStyleUtils.resolveLook(setting, true);
    LinkStyleUtils.pickLayout(setting, LinkDisplayType.CARD);
    assertNull(setting.getColor());
    setting.setColor("#FF000080");
    LinkStyleUtils.pickLayout(setting, LinkDisplayType.COLUMN);
    assertEquals("#FF000080", setting.getColor());
  }

  @Test
  public void shouldAcceptTheIconSizeOfAListSavedBeforeItCouldBeSet() {
    assertTrue(LinkStyleUtils.isIconSize(0));
    assertTrue(LinkStyleUtils.isIconSize(12));
    assertTrue(LinkStyleUtils.isIconSize(80));
    assertFalse(LinkStyleUtils.isIconSize(11));
    assertFalse(LinkStyleUtils.isIconSize(81));
  }

  @Test
  public void shouldAlignAColumnToTheStartCenteredAsTheDrawerDoes() {
    LinkSetting setting = LinkStyleUtils.newLinkSetting();
    LinkStyleUtils.pickLayout(setting, LinkDisplayType.COLUMN);
    assertEquals(LinkAlignType.START, setting.getHAlign());
    assertEquals(LinkAlignType.CENTER, setting.getVAlign());
    LinkStyleUtils.pickLayout(setting, LinkDisplayType.ROW);
    assertEquals(LinkAlignType.START, setting.getHAlign());
  }

  @Test
  public void shouldStartANewListLeftAndMiddle() {
    LinkSetting setting = LinkStyleUtils.newLinkSetting();
    assertEquals(LinkAlignType.START, setting.getHAlign());
    assertEquals(LinkAlignType.CENTER, setting.getVAlign());
  }

  @Test
  public void shouldPickTheHoverOfEachLayout() {
    LinkSetting setting = LinkStyleUtils.newLinkSetting();
    LinkStyleUtils.pickLayout(setting, LinkDisplayType.ROW);
    assertEquals(LinkHoverEffect.NONE, setting.getHoverEffect());
    LinkStyleUtils.pickLayout(setting, LinkDisplayType.COLUMN);
    assertEquals(LinkHoverEffect.NONE, setting.getHoverEffect());
    LinkStyleUtils.pickLayout(setting, LinkDisplayType.CARD);
    assertEquals(LinkHoverEffect.SHINE, setting.getHoverEffect());
  }

  private LinkSetting savedBefore(LinkDisplayType type) {
    LinkSetting setting = new LinkSetting();
    setting.setType(type);
    setting.setIconSize(34);
    setting.setShowName(true);
    return setting;
  }

}
