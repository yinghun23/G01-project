package com.g01.ticket.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.g01.ticket.modules.auth.entity.SysUser;
import com.g01.ticket.modules.auth.mapper.SysUserMapper;
import com.g01.ticket.security.JwtUtil;
import com.g01.ticket.security.LoginUser;
import com.g01.ticket.security.RoleCode;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class CPartApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private SysUserMapper sysUserMapper;
    @Autowired
    private JwtUtil jwtUtil;

    @Test
    void ticketListShowsAllTicketsToEveryRoleAndCapsPageSize() throws Exception {
        JsonNode dispatcher = getJson("/api/tickets", "15", "pageSize", "100");
        assertThat(dispatcher.path("code").asInt()).isEqualTo(200);
        assertThat(dispatcher.path("data").path("total").asLong()).isEqualTo(15);
        assertThat(dispatcher.path("data").path("pageSize").asLong()).isEqualTo(50);

        // 三个角色都能看到全部工单的简略信息，完整详情由 /tickets/{id} 按归属降级
        assertThat(getJson("/api/tickets", "1", "pageSize", "50").path("data").path("total").asLong())
                .isEqualTo(15);
        assertThat(getJson("/api/tickets", "5", "pageSize", "50").path("data").path("total").asLong())
                .isEqualTo(15);

        // 「仅我的」入口仍按归属过滤
        JsonNode reporterMine = getJson("/api/tickets/mine", "1", "pageSize", "50");
        assertThat(reporterMine.path("data").path("total").asLong()).isEqualTo(7);
        for (JsonNode record : reporterMine.path("data").path("list")) {
            assertThat(record.path("reporterId").asLong()).isEqualTo(1L);
        }
        JsonNode engineerMine = getJson("/api/tickets/mine", "6", "pageSize", "50");
        assertThat(engineerMine.path("data").path("total").asLong()).isEqualTo(1);
    }

    @Test
    void ticketListFiltersByStatusCategoryPriorityKeywordAndSubmitTime() throws Exception {
        JsonNode combined = getJson("/api/tickets", "15", "status", "CLOSED",
                "categoryId", "1", "priority", "2");
        assertThat(combined.path("data").path("total").asLong()).isEqualTo(2);

        JsonNode byKeyword = getJson("/api/tickets", "15", "keyword", "空调");
        assertThat(byKeyword.path("data").path("total").asLong()).isEqualTo(5);

        JsonNode byRange = getJson("/api/tickets", "15",
                "startTime", "2026-12-14 00:00:00",
                "endTime", "2026-12-16 23:59:59");
        assertThat(byRange.path("data").path("total").asLong()).isEqualTo(3);

        JsonNode reversedRange = getJson("/api/tickets", "15",
                "startTime", "2026-12-16 00:00:00", "endTime", "2026-12-14 00:00:00");
        assertThat(reversedRange.path("code").asInt()).isEqualTo(400);
        JsonNode badStatus = getJson("/api/tickets", "15", "status", "NOT_A_STATUS");
        assertThat(badStatus.path("code").asInt()).isEqualTo(400);
    }

    @Test
    void ticketDetailIsMaskedForOwnerAndBriefForOthers() throws Exception {
        JsonNode detail = getJson("/api/tickets/1", "15");
        JsonNode data = detail.path("data");
        assertThat(data.path("categoryName").asText()).isEqualTo("空调");
        assertThat(data.path("reporterPhone").asText()).isEqualTo("138****2001");
        assertThat(data.path("assigneePhone").asText()).isEqualTo("138****3001");
        assertThat(data.path("latestSuggestion").path("id").asLong()).isEqualTo(1L);
        assertThat(data.path("records")).hasSize(3);
        assertThat(data.path("statusLogs")).hasSize(5);
        assertThat(data.path("submitTime").asText()).isEqualTo("2026-12-01 09:00:00");

        JsonNode reporterOwn = getJson("/api/tickets/1", "1");
        assertThat(reporterOwn.path("code").asInt()).isEqualTo(200);
        assertThat(reporterOwn.path("data").path("fullDetail").asBoolean()).isTrue();

        // 非归属人不再 403，而是只拿到简略信息
        JsonNode reporterBrief = getJson("/api/tickets/2", "1");
        assertThat(reporterBrief.path("code").asInt()).isEqualTo(200);
        assertThat(reporterBrief.path("data").path("fullDetail").asBoolean()).isFalse();
        assertThat(reporterBrief.path("data").path("title").asText()).isNotEmpty();
        assertThat(reporterBrief.path("data").path("description").asText()).isEmpty();
        assertThat(reporterBrief.path("data").path("reporterPhone").asText()).isEmpty();
        assertThat(reporterBrief.path("data").path("latestSuggestion").isMissingNode()
                || reporterBrief.path("data").path("latestSuggestion").isNull()).isTrue();
        assertThat(reporterBrief.path("data").path("records")).hasSize(0);
        assertThat(reporterBrief.path("data").path("statusLogs")).hasSize(0);

        JsonNode engineerBrief = getJson("/api/tickets/1", "6");
        assertThat(engineerBrief.path("data").path("fullDetail").asBoolean()).isFalse();
        JsonNode engineerOwn = getJson("/api/tickets/2", "6");
        assertThat(engineerOwn.path("code").asInt()).isEqualTo(200);
        assertThat(engineerOwn.path("data").path("fullDetail").asBoolean()).isTrue();

        // 单查记录/日志端点仍做归属校验，避免绕过简略视图
        assertThat(getJson("/api/tickets/2/status-logs", "1").path("code").asInt()).isEqualTo(403);
        assertThat(getJson("/api/tickets/2/records", "1").path("code").asInt()).isEqualTo(403);
        assertThat(getJson("/api/tickets/9999", "15").path("code").asInt()).isEqualTo(404);

        JsonNode noAuth = perform(get("/api/tickets/1"));
        assertThat(noAuth.path("code").asInt()).isEqualTo(401);
    }

    @Test
    void ticketDetailedRecordsAndStatusLogsAreSortedAndCountable() throws Exception {
        JsonNode reworked = getJson("/api/tickets/7", "15");
        assertThat(reworked.path("data").path("records")).hasSize(5);
        assertThat(reworked.path("data").path("statusLogs")).hasSize(7);
        assertThat(reworked.path("data").path("reworkCount").asInt()).isEqualTo(1);

        JsonNode logs = getJson("/api/tickets/7/status-logs", "15");
        JsonNode logArray = logs.path("data");
        assertThat(logArray).hasSize(7);
        assertThat(isNullOrMissing(logArray.get(0).path("fromStatus"))).isTrue();
        assertThat(logArray.get(0).path("toStatus").asText()).isEqualTo("SUBMITTED");
        assertThat(logArray.get(logArray.size() - 1).path("toStatus").asText()).isEqualTo("CLOSED");

        JsonNode records = getJson("/api/tickets/7/records", "15");
        assertThat(records.path("data")).hasSize(5);
        List<String> actions = new ArrayList<>();
        for (JsonNode record : records.path("data")) {
            actions.add(record.path("action").asText());
        }
        assertThat(actions).containsExactly("SUBMIT", "CONFIRM", "FINISH", "REWORK", "FINISH");

        JsonNode degraded = getJson("/api/tickets/15", "15");
        JsonNode latest = degraded.path("data").path("latestSuggestion");
        assertThat(latest.path("id").asLong()).isEqualTo(15L);
        assertThat(isNullOrMissing(latest.path("suggestedCategoryId"))).isTrue();
        assertThat(degraded.path("data").path("records")).hasSize(1);
        assertThat(degraded.path("data").path("statusLogs")).hasSize(1);
    }

    @Test
    void statisticsMatchSeedData() throws Exception {
        JsonNode overview = getJson("/api/stats/overview", "15");
        JsonNode overviewData = overview.path("data");
        assertThat(overviewData.path("totalTickets").asLong()).isEqualTo(15);
        assertThat(overviewData.path("statusCounts").path("CLOSED").asLong()).isEqualTo(10);
        assertThat(overviewData.path("statusCounts").path("SUBMITTED").asLong()).isEqualTo(2);
        assertThat(overviewData.path("statusCounts").path("AI_SUGGESTED").asLong()).isZero();

        JsonNode adoption = getJson("/api/stats/adoption", "15");
        JsonNode adoptionData = adoption.path("data");
        assertThat(adoptionData.path("totalCount").asLong()).isEqualTo(15);
        assertThat(adoptionData.path("adoptedCount").asLong()).isEqualTo(11);
        assertThat(adoptionData.path("adoptionRate").decimalValue()).isEqualByComparingTo("73.33");
        assertThat(adoptionData.path("rejectedCount").asLong()).isEqualTo(4);
        assertThat(adoptionData.path("rejectionRate").decimalValue()).isEqualByComparingTo("26.67");
        assertThat(adoptionData.path("groups")).hasSize(10);
        JsonNode acGroup = findGroup(adoptionData.path("groups"), 1L);
        assertThat(acGroup.path("totalCount").asLong()).isEqualTo(5);
        assertThat(acGroup.path("adoptedCount").asLong()).isEqualTo(4);
        assertThat(acGroup.path("adoptionRate").decimalValue()).isEqualByComparingTo("80.00");
        assertThat(acGroup.path("rejectedCount").asLong()).isEqualTo(1);
        assertThat(acGroup.path("rejectionRate").decimalValue()).isEqualByComparingTo("20.00");
        long groupedTotal = 0;
        long groupedAdopted = 0;
        long groupedRejected = 0;
        for (JsonNode group : adoptionData.path("groups")) {
            groupedTotal += group.path("totalCount").asLong();
            groupedAdopted += group.path("adoptedCount").asLong();
            groupedRejected += group.path("rejectedCount").asLong();
        }
        assertThat(groupedTotal).isEqualTo(14);
        assertThat(groupedAdopted).isEqualTo(11);
        assertThat(groupedRejected).isEqualTo(3);

        JsonNode filtered = getJson("/api/stats/adoption", "15",
                "startTime", "2026-12-14 00:00:00", "endTime", "2026-12-14 23:59:59");
        assertThat(filtered.path("data").path("totalCount").asLong()).isEqualTo(1);
        assertThat(filtered.path("data").path("adoptedCount").asLong()).isEqualTo(1);
        assertThat(filtered.path("data").path("adoptionRate").decimalValue())
                .isEqualByComparingTo("100.00");
        assertThat(filtered.path("data").path("rejectedCount").asLong()).isZero();
        assertThat(filtered.path("data").path("rejectionRate").decimalValue())
                .isEqualByComparingTo("0.00");

        JsonNode duration = getJson("/api/stats/duration", "15");
        JsonNode durationData = duration.path("data");
        assertThat(durationData.path("closedCount").asLong()).isEqualTo(10);
        assertThat(durationData.path("avgMinutes").decimalValue()).isEqualByComparingTo("331.10");
        assertThat(durationData.path("groups")).hasSize(10);
        JsonNode acDuration = findGroup(durationData.path("groups"), 1L);
        assertThat(acDuration.path("closedCount").asLong()).isEqualTo(2);
        assertThat(acDuration.path("avgMinutes").decimalValue()).isEqualByComparingTo("770.00");

        assertThat(getJson("/api/stats/overview", "1").path("code").asInt()).isEqualTo(403);
        assertThat(getJson("/api/stats/overview", "5").path("code").asInt()).isEqualTo(403);
    }

    @Test
    void suggestionPreviewAndDetailRespectRulesAndRoles() throws Exception {
        JsonNode preview = postJson("/api/ai/suggest", "1", Map.of(
                "title", "教室空调不制冷，漏水",
                "description", "空调不制冷，漏水，有异味"));
        JsonNode previewData = preview.path("data");
        assertThat(preview.path("code").asInt()).isEqualTo(200);
        assertThat(previewData.path("suggestedCategoryId").asLong()).isEqualTo(1L);
        assertThat(previewData.path("suggestedEngineerId").asLong()).isNotZero();
        assertThat(previewData.path("candidates").size()).isGreaterThan(0);
        for (JsonNode candidate : previewData.path("candidates")) {
            assertThat(candidate.path("engineerId").asLong()).isNotEqualTo(9L);
            assertThat(candidate.path("engineerId").asLong()).isNotEqualTo(10L);
            assertThat(candidate.path("onDuty").asInt()).isEqualTo(1);
            assertThat(candidate.path("currentLoad").asInt())
                    .isLessThan(candidate.path("capacity").asInt());
            assertThat(candidate.path("skills").asText()).contains("AC");
        }

        JsonNode noMatch = postJson("/api/ai/suggest", "1", Map.of(
                "title", "今天天气不错", "description", "随便说说"));
        assertThat(isNullOrMissing(noMatch.path("data").path("suggestedCategoryId"))).isTrue();
        assertThat(isNullOrMissing(noMatch.path("data").path("suggestedEngineerId"))).isTrue();
        assertThat(noMatch.path("data").path("confidence").decimalValue()).isEqualByComparingTo("0.000");
        assertThat(noMatch.path("data").path("lowConfidence").asBoolean()).isTrue();
        assertThat(noMatch.path("data").path("candidates")).isEmpty();

        JsonNode low = postJson("/api/ai/suggest", "1", Map.of(
                "title", "空调咨询", "description", "想了解温度调试"));
        assertThat(low.path("data").path("suggestedCategoryId").asLong()).isEqualTo(1L);
        assertThat(low.path("data").path("lowConfidence").asBoolean()).isTrue();
        assertThat(low.path("data").path("reason").asText()).startsWith("【低置信】");

        JsonNode forbidden = postJson("/api/ai/suggest", "5", Map.of(
                "title", "空调", "description", "空调"));
        assertThat(forbidden.path("code").asInt()).isEqualTo(403);

        JsonNode invalid = postJson("/api/ai/suggest", "1", Map.of("description", "空调"));
        assertThat(invalid.path("code").asInt()).isEqualTo(400);

        JsonNode detail = getJson("/api/tickets/11/suggestion", "15");
        JsonNode detailData = detail.path("data");
        assertThat(detailData.path("id").asLong()).isEqualTo(11L);
        assertThat(detailData.path("suggestedCategoryId").asLong()).isEqualTo(1L);
        assertThat(detailData.path("lowConfidence").asBoolean()).isTrue();
        assertThat(detailData.path("candidates").size()).isGreaterThan(0);

        JsonNode emptyDetail = getJson("/api/tickets/15/suggestion", "15");
        JsonNode emptyData = emptyDetail.path("data");
        assertThat(emptyData.path("id").asLong()).isEqualTo(15L);
        assertThat(isNullOrMissing(emptyData.path("suggestedCategoryId"))).isTrue();
        assertThat(emptyData.path("confidence").decimalValue()).isEqualByComparingTo("0.000");
        assertThat(emptyData.path("lowConfidence").asBoolean()).isFalse();
        assertThat(emptyData.path("candidates")).isEmpty();

        assertThat(getJson("/api/tickets/1/suggestion", "5").path("code").asInt()).isEqualTo(403);
    }

    @Test
    void openApiContainsTheCEndpoints() throws Exception {
        JsonNode docs = getJsonPublic("/v3/api-docs");
        List<String> cPaths = List.of(
                "/api/tickets",
                "/api/tickets/mine",
                "/api/tickets/{id}",
                "/api/tickets/{id}/status-logs",
                "/api/tickets/{id}/records",
                "/api/tickets/{id}/suggestion",
                "/api/ai/suggest",
                "/api/stats/overview",
                "/api/stats/adoption",
                "/api/stats/duration");
        for (String path : cPaths) {
            assertThat(docs.path("paths").has(path)).as("OpenAPI path " + path).isTrue();
        }
        JsonNode ticketListParams = docs.path("paths").path("/api/tickets").path("get").path("parameters");
        List<String> names = new ArrayList<>();
        for (JsonNode parameter : ticketListParams) {
            names.add(parameter.path("name").asText());
        }
        assertThat(names).contains("status", "categoryId", "startTime", "pageSize");
    }

    private JsonNode findGroup(JsonNode groups, long categoryId) {
        for (JsonNode group : groups) {
            if (group.path("categoryId").asLong() == categoryId) {
                return group;
            }
        }
        throw new AssertionError("category group not found: " + categoryId);
    }

    private boolean isNullOrMissing(JsonNode node) {
        return node.isMissingNode() || node.isNull();
    }

    private JsonNode getJson(String path, String userId, String... params) throws Exception {
        MockHttpServletRequestBuilder builder = get(path);
        if (userId != null) {
            builder.header("Authorization", "Bearer " + tokenFor(userId));
        }
        for (int i = 0; i + 1 < params.length; i += 2) {
            builder.param(params[i], params[i + 1]);
        }
        return perform(builder);
    }

    private JsonNode postJson(String path, String userId, Map<String, String> body) throws Exception {
        MockHttpServletRequestBuilder builder = post(path)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body));
        if (userId != null) {
            builder.header("Authorization", "Bearer " + tokenFor(userId));
        }
        return perform(builder);
    }

    private String tokenFor(String userId) {
        SysUser user = sysUserMapper.selectById(Long.parseLong(userId));
        if (user == null) {
            throw new AssertionError("test user not found: " + userId);
        }
        LoginUser loginUser = LoginUser.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .realName(user.getRealName())
                .role(RoleCode.of(user.getRoleCode()))
                .dept(user.getDept())
                .build();
        return jwtUtil.generate(loginUser);
    }

    private JsonNode getJsonPublic(String path) throws Exception {
        return perform(get(path));
    }

    private JsonNode perform(MockHttpServletRequestBuilder builder) throws Exception {
        MvcResult result = mockMvc.perform(builder).andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsByteArray());
    }
}
