<%@ page import="org.apache.commons.text.StringEscapeUtils" %>
<%@ page import="org.exoplatform.container.ExoContainerContext" %>
<%@ page import="java.util.Set" %>
<%@ page import="io.meeds.content.block.service.ContentBlockService" %>
<%@ taglib uri="http://java.sun.com/portlet_2_0" prefix="portlet" %>
<portlet:defineObjects />
<%
  String name = (String) request.getAttribute("settingName");
  boolean canEdit = (boolean) request.getAttribute("canEdit");
  String portletName = portletConfig.getPortletName();
  String id = "Block-" + portletName + "-" + renderRequest.getWindowID();
  ContentBlockService contentBlockService = ExoContainerContext.getService(ContentBlockService.class);
  int imageUploadLimit = contentBlockService.getImageUploadLimit();
  int videoUploadLimit = contentBlockService.getVideoUploadLimit();
  // Read for the applications whose settings tell a page anyone may view apart: the video of a document warns there
  boolean publicPage = canEdit && Set.of("Video", "Button", "Tabs").contains(portletName) && contentBlockService.isPublic(name);
%>
<div class="VuetifyApp">
  <div data-app="true"
    class="v-application transparent v-application--is-ltr theme--light" flat=""
    id="<%=id%>">
    <script type="text/javascript">
      require(['PORTLET/content/<%=portletName%>'], app => app.init('<%=id%>', '<%=StringEscapeUtils.escapeEcmaScript(name)%>', <%=canEdit%>, <%=imageUploadLimit%>, <%=videoUploadLimit%>, <%=publicPage%>));
    </script>
  </div>
</div>
