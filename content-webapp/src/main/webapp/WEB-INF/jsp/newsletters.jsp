<%--
  This file is part of the Meeds project (https://meeds.io/).

  Copyright (C) 2026 Meeds Association contact@meeds.io

  This program is free software; you can redistribute it and/or
  modify it under the terms of the GNU Lesser General Public
  License as published by the Free Software Foundation; either
  version 3 of the License, or (at your option) any later version.
  This program is distributed in the hope that it will be useful,
  but WITHOUT ANY WARRANTY; without even the implied warranty of
  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
  Lesser General Public License for more details.

  You should have received a copy of the GNU Lesser General Public License
  along with this program; if not, write to the Free Software Foundation,
  Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301, USA.
--%>
<%@ taglib uri="http://java.sun.com/portlet_2_0" prefix="portlet" %>
<%@ page import="org.exoplatform.container.ExoContainerContext" %>
<%@ page import="org.exoplatform.portal.config.UserACL" %>
<%@ page import="org.exoplatform.social.webui.Utils" %>
<%@ page import="io.meeds.content.newsletter.service.NewsletterService" %>
<portlet:defineObjects />
<%
  String username = request.getRemoteUser();
  boolean canCreate = ExoContainerContext.getService(NewsletterService.class).canCreate(username);
  UserACL userAcl = ExoContainerContext.getService(UserACL.class);
  boolean isAdministrator = userAcl.isAdministrator(userAcl.getUserIdentity(username));
  String id = "Newsletters" + renderRequest.getWindowID();
%>
<div class="VuetifyApp">
  <div data-app="true"
    class="v-application transparent v-application--is-ltr theme--light" flat=""
    id="<%=id%>">
    <script type="text/javascript">
      require(['PORTLET/content/Newsletters'], app => app.init(<%=Utils.toScriptString(id)%>, <%=canCreate%>, <%=isAdministrator%>));
    </script>
  </div>
</div>
