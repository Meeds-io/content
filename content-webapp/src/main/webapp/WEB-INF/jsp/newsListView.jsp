<%@page import="org.exoplatform.services.security.ConversationState"%>
<%@page import="org.exoplatform.services.security.Identity"%>
<%@ page import="io.meeds.content.news.utils.NewsUtils" %>
<%@ page import="io.meeds.content.news.service.NewsTargetingService" %>
<%@ page import="io.meeds.content.util.NewsListSettingValues" %>
<%@ page import="io.meeds.content.util.UrlComponentUtils" %>
<%@ page import="org.exoplatform.container.ExoContainerContext" %>
<%@ page import="org.exoplatform.web.PortalHttpServletResponseWrapper" %>
<%@ page import="org.exoplatform.portal.application.PortalRequestContext" %>
<%@ page import="static org.exoplatform.social.core.space.SpaceUtils.getSpaceByContext" %>
<%@ page import="org.exoplatform.social.core.space.model.Space" %>
<%@ page import="org.exoplatform.social.webui.Utils" %>
<%@ taglib uri="http://java.sun.com/portlet_2_0" prefix="portlet" %>

<portlet:defineObjects />
<portlet:actionURL var="saveSettingsURL" />

<div id="newsListViewApp" class="VuetifyApp">
  <%
    String applicationId;
    Object applicationIdParam = request.getAttribute("applicationId");
    if (applicationIdParam instanceof String[]) {
      applicationId = ((String[]) applicationIdParam)[0];
    } else {
      applicationId = (String) applicationIdParam;
    }
    int generatedId = (int) (Math.random() * 1000000l);
    String appId = "news-list-view-" + generatedId;
    String[] viewTemplateParams = (String[]) request.getAttribute("viewTemplate");
    String[] newsTargetParams = (String[]) request.getAttribute("newsTarget");
    String[] headerParams = (String[]) request.getAttribute("header");
    String[] limitParams = (String[]) request.getAttribute("limit");
    String[] showHeaderParams = (String[]) request.getAttribute("showHeader");
    String[] showSeeAllParams = (String[]) request.getAttribute("showSeeAll");
    String[] showArticleTitleParams = (String[]) request.getAttribute("showArticleTitle");
    String[] showArticleSummaryParams = (String[]) request.getAttribute("showArticleSummary");
    String[] showArticleImageParams = (String[]) request.getAttribute("showArticleImage");
    String[] showArticleAuthorParams = (String[]) request.getAttribute("showArticleAuthor");
    String[] showArticleSpaceParams = (String[]) request.getAttribute("showArticleSpace");
    String[] showArticleReactionsParams = (String[]) request.getAttribute("showArticleReactions");
    String[] showArticleDateParams = (String[]) request.getAttribute("showArticleDate");
    String[] seeAllUrlParams = (String[]) request.getAttribute("seeAllUrl");
    String[] articlesSourceOptionParams = (String[]) request.getAttribute("articlesSourceOption");
    String[] selectedArticleIdsParams  = (String[]) request.getAttribute("selectedArticleIds");
    String viewTemplate = viewTemplateParams == null || viewTemplateParams.length == 0 ? "": viewTemplateParams[0];
    String storedNewsTarget = newsTargetParams == null || newsTargetParams.length == 0 ? "": newsTargetParams[0];
    String newsTarget = NewsListSettingValues.targetOrDefault(storedNewsTarget,
                                                              ExoContainerContext.getService(NewsTargetingService.class));
    String headerTitle = headerParams == null || headerParams.length == 0 ? "": headerParams[0];
    String limit = NewsListSettingValues.limitOrDefault(limitParams == null || limitParams.length == 0 ? "4": limitParams[0]);
    String showHeader = showHeaderParams == null || showHeaderParams.length == 0 ? "true": showHeaderParams[0];
    String showSeeAll = showSeeAllParams == null || showSeeAllParams.length == 0 ? "true": showSeeAllParams[0];
    String showArticleTitle = showArticleTitleParams == null || showArticleTitleParams.length == 0 ? "true": showArticleTitleParams[0];
    String showArticleSummary = showArticleSummaryParams == null || showArticleSummaryParams.length == 0 ? "true": showArticleSummaryParams[0];
    String showArticleImage = showArticleImageParams == null || showArticleImageParams.length == 0 ? "true": showArticleImageParams[0];
    String showArticleAuthor = showArticleAuthorParams == null || showArticleAuthorParams.length == 0 ? "true": showArticleAuthorParams[0];
    String showArticleDate = showArticleDateParams == null || showArticleDateParams.length == 0 ? "true": showArticleDateParams[0];
    String showArticleSpace = showArticleSpaceParams == null || showArticleSpaceParams.length == 0 ? "true": showArticleSpaceParams[0];
    String showArticleReactions = showArticleReactionsParams == null || showArticleReactionsParams.length == 0 ? "true": showArticleReactionsParams[0];
    String seeAllUrl = NewsListSettingValues.seeAllUrlOrDefault(seeAllUrlParams == null || seeAllUrlParams.length == 0 ? "": seeAllUrlParams[0]);
    String articlesSourceOption = NewsListSettingValues.sourceOrDefault(storedNewsTarget,
                                                                        articlesSourceOptionParams == null || articlesSourceOptionParams.length == 0 ? "" : articlesSourceOptionParams[0]);
    String selectedArticleIdsString = selectedArticleIdsParams == null || selectedArticleIdsParams.length == 0 ? null : String.join(",", selectedArticleIdsParams);

    ConversationState conversationState = ConversationState.getCurrent();
    Identity currentIdentity = null;
    if (conversationState != null) {
      currentIdentity = ConversationState.getCurrent().getIdentity();
    }

    PortalRequestContext rcontext = PortalRequestContext.getCurrentInstance();
    PortalHttpServletResponseWrapper responseWrapper = ( PortalHttpServletResponseWrapper ) rcontext.getResponse();
    // The browser asks this list while the scripts load, and uses its answer only for the exact request that
    // NewsListService.js#getNewsListByTarget sends. None is announced while the view derives its own limit
    if (newsTarget != null && !newsTarget.isBlank() && !limit.isEmpty()) {
      String newsListUrl = "/content/rest/contents/byTarget/" + UrlComponentUtils.encodeUrlComponent(newsTarget) + "?offset=0&limit=" + limit + "&returnSize=true";
      responseWrapper.addHeader("Link", "<" + newsListUrl + ">; rel=preload; as=fetch; crossorigin=use-credentials", false);
    }
    // the instance's edit right, the one its settings save checks
    boolean hasEditPermission = Boolean.TRUE.equals(request.getAttribute("canEdit"));
    Space currentSpace = getSpaceByContext();
    boolean canCreateNewsPublishTarget = NewsUtils.canCreateNewsPublishTargets(currentIdentity, currentSpace != null ? currentSpace.getSpaceId() : null);
    boolean canManageNewsPublishTargets = NewsUtils.canManageNewsPublishTargets(currentIdentity);
    String settingName = (String) request.getAttribute("settingName");
    boolean allowHide = Boolean.TRUE.equals(request.getAttribute("allowHide"));
    boolean hidden = Boolean.TRUE.equals(request.getAttribute("hidden"));
    boolean hiddenByUsers = Boolean.TRUE.equals(request.getAttribute("hiddenByUsers"));
  %>
  <div class="news-list-view-app" id="<%= appId %>">
    <script type="text/javascript">
      require(['PORTLET/content/NewsListView'], app => app.init({
        applicationId: <%=Utils.toScriptString(applicationId)%>,
        appId: <%=Utils.toScriptString(appId)%>,
        saveSettingsURL: <%=Utils.toScriptString(saveSettingsURL)%>,
        viewTemplate: <%=viewTemplate == null ? "null" : Utils.toScriptString(viewTemplate)%>,
        newsTarget: <%=newsTarget == null ? "null" : Utils.toScriptString(newsTarget)%>,
        headerTitle: <%=headerTitle == null ? "null" : Utils.toScriptString(headerTitle)%>,
        showHeader: <%=showHeader == null ? "null" : Utils.toScriptString(showHeader)%>,
        limit: <%=limit == null ? "null" : Utils.toScriptString(limit)%>,
        showSeeAll: <%=showSeeAll == null ? "null" : Utils.toScriptString(showSeeAll)%>,
        showArticleTitle: <%=showArticleTitle == null ? "null" : Utils.toScriptString(showArticleTitle)%>,
        showArticleSummary: <%=showArticleSummary == null ? "null" : Utils.toScriptString(showArticleSummary)%>,
        showArticleImage: <%=showArticleImage == null ? "null" : Utils.toScriptString(showArticleImage)%>,
        showArticleAuthor: <%=showArticleAuthor == null ? "null" : Utils.toScriptString(showArticleAuthor)%>,
        showArticleSpace: <%=showArticleSpace == null ? "null" : Utils.toScriptString(showArticleSpace)%>,
        showArticleReactions: <%=showArticleReactions == null ? "null" : Utils.toScriptString(showArticleReactions)%>,
        showArticleDate: <%=showArticleDate == null ? "null" : Utils.toScriptString(showArticleDate)%>,
        seeAllUrl: <%=seeAllUrl == null ? "null" : Utils.toScriptString(seeAllUrl)%>,
        canEdit: <%= hasEditPermission %>,
        settingName: <%=settingName == null ? "null" : Utils.toScriptString(settingName)%>,
        allowHide: <%= allowHide %>,
        hidden: <%= hidden %>,
        hiddenByUsers: <%= hiddenByUsers %>,
        canManageNewsPublishTargets: <%=canManageNewsPublishTargets%>,
        canCreateNewsTarget: <%=canCreateNewsPublishTarget%>,
        articlesSourceOption: <%=articlesSourceOption == null ? "null" : Utils.toScriptString(articlesSourceOption)%>,
        selectedArticleIds: <%=selectedArticleIdsString == null ? "null" : Utils.toScriptString(selectedArticleIdsString)%>
      }));
    </script>
  </div>
</div>
