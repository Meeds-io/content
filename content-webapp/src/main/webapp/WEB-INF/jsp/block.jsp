<%@ page import="org.apache.commons.text.StringEscapeUtils" %>
<%@ page import="org.exoplatform.container.ExoContainerContext" %>
<%@ page import="io.meeds.content.block.service.ContentBlockService" %>
<%@ taglib uri="http://java.sun.com/portlet_2_0" prefix="portlet" %>
<portlet:defineObjects />
<%
  String name = (String) request.getAttribute("settingName");
  boolean canEdit = (boolean) request.getAttribute("canEdit");
  String portletName = portletConfig.getPortletName();
  String id = "Block-" + portletName + "-" + renderRequest.getWindowID();
  int imageUploadLimit = ExoContainerContext.getService(ContentBlockService.class).getImageUploadLimit();
%>
<div class="VuetifyApp">
  <div data-app="true"
    class="v-application transparent v-application--is-ltr theme--light" flat=""
    id="<%=id%>">
    <script type="text/javascript">
      require(['PORTLET/content/<%=portletName%>'], app => app.init('<%=id%>', '<%=StringEscapeUtils.escapeEcmaScript(name)%>', <%=canEdit%>, <%=imageUploadLimit%>));
    </script>
  </div>
</div>
