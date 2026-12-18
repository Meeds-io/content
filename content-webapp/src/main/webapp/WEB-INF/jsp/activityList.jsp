<%@ taglib uri="http://java.sun.com/portlet_2_0" prefix="portlet" %>
<%@ page import="org.exoplatform.social.webui.Utils" %>
<portlet:defineObjects />
<portlet:actionURL var="saveSettingsURL" />
<%
  String applicationId = (String) request.getAttribute("applicationId");
  String pageRef = (String) request.getAttribute("pageRef");
  boolean canEdit = Boolean.TRUE.equals(request.getAttribute("canEdit"));
  boolean administrator = Boolean.TRUE.equals(request.getAttribute("administrator"));
  String settings = (String) request.getAttribute("settings");
  String appId = "ActivityList" + renderRequest.getWindowID();
%>
<div class="VuetifyApp">
  <div data-app="true"
    class="v-application transparent v-application--is-ltr theme--light" flat=""
    id="<%=appId%>">
    <script type="text/javascript">
      require(['PORTLET/content/ActivityList'], app => app.init({
        appId: <%=Utils.toScriptString(appId)%>,
        applicationId: <%=Utils.toScriptString(applicationId)%>,
        pageRef: <%=Utils.toScriptString(pageRef)%>,
        saveSettingsURL: <%=Utils.toScriptString(saveSettingsURL)%>,
        canEdit: <%=canEdit%>,
        administrator: <%=administrator%>,
        settings: <%=Utils.toScriptString(settings)%>,
      }));
    </script>
  </div>
</div>
