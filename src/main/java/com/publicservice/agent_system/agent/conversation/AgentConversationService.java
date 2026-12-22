package com.publicservice.agent_system.agent.conversation;

import com.publicservice.agent_system.agent.AgentChatResponse.Source;
import com.publicservice.agent_system.agent.AgentChatResponse.ToolCallLog;
import com.publicservice.agent_system.auth.LoginEmployee;
import com.publicservice.agent_system.employee.EmployeeRepository;
import com.publicservice.agent_system.global.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * AI 대화 기록의 DB 저장/조회 담당.
 * AgentService와 분리한 이유: AI 호출(수 초~수십 초) 동안 DB 트랜잭션을 잡고 있지 않기 위해
 *   → 질문 저장(짧은 트랜잭션) → AI 호출(트랜잭션 없음) → 답변 저장(짧은 트랜잭션)
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AgentConversationService {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final AgentConversationRepository conversationRepository;
    private final AgentMessageRepository messageRepository;
    private final EmployeeRepository employeeRepository;

    /** AI에게 보낼 대화 기록 한 줄 */
    public record HistoryMessage(AgentMessageRole role, String content) {
    }

    /** 질문 저장 결과: 대화방 번호 + AI에게 보낼 최근 대화(방금 질문 포함) */
    public record PreparedChat(Long conversationId, List<HistoryMessage> history) {
    }

    // ===================== 조회 =====================

    public List<AgentConversationResponse> findMine(LoginEmployee user) {
        return conversationRepository.findTop30ByEmployee_IdOrderByUpdatedAtDesc(user.getEmployeeId()).stream()
                .map(AgentConversationResponse::from)
                .toList();
    }

    public List<AgentMessageResponse> findMessages(Long conversationId, LoginEmployee user) {
        getMine(conversationId, user);
        return messageRepository.findByConversation_IdOrderByIdAsc(conversationId).stream()
                .map(m -> new AgentMessageResponse(m.getId(), m.getRole().name().toLowerCase(), m.getContent(),
                        readToolCalls(m.getToolCallsJson()), readSources(m.getSourcesJson()), m.getCreatedAt()))
                .toList();
    }

    // ===================== 저장 =====================

    @Transactional
    public PreparedChat saveQuestion(Long conversationId, String question, LoginEmployee user) {
        LocalDateTime now = LocalDateTime.now();
        AgentConversation conversation = (conversationId == null)
                ? conversationRepository.save(AgentConversation.start(
                        employeeRepository.getReferenceById(user.getEmployeeId()), question, now))
                : getMine(conversationId, user);
        conversation.touch(now);
        messageRepository.save(AgentMessage.of(conversation, AgentMessageRole.USER, question, null, null, now));

        // 최근 10개만 AI에게 보낸다 (오래된 대화까지 보내면 느려지고 비용·오답이 늘어남)
        List<AgentMessage> recent = new ArrayList<>(
                messageRepository.findTop10ByConversation_IdOrderByIdDesc(conversation.getId()));
        Collections.reverse(recent);
        List<HistoryMessage> history = recent.stream()
                .map(m -> new HistoryMessage(m.getRole(), m.getContent()))
                .toList();
        return new PreparedChat(conversation.getId(), history);
    }

    @Transactional
    public void saveAnswer(Long conversationId, String answer, List<ToolCallLog> toolCalls, List<Source> sources) {
        AgentConversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new NotFoundException("AGENT_CONVERSATION_NOT_FOUND", "대화를 찾을 수 없습니다."));
        LocalDateTime now = LocalDateTime.now();
        conversation.touch(now);
        String toolCallsJson = toolCalls.isEmpty() ? null : JSON.writeValueAsString(toolCalls);
        String sourcesJson = sources.isEmpty() ? null : JSON.writeValueAsString(sources);
        messageRepository.save(AgentMessage.of(conversation, AgentMessageRole.ASSISTANT, answer,
                toolCallsJson, sourcesJson, now));
    }

    @Transactional
    public void delete(Long conversationId, LoginEmployee user) {
        conversationRepository.delete(getMine(conversationId, user));   // 메시지는 DB의 ON DELETE CASCADE로 함께 삭제
    }

    // ===================== 내부 =====================

    /** 내 대화만 꺼낸다. 남의 대화 번호면 "없음"(404)으로 응답해 존재 여부도 알려주지 않음 */
    private AgentConversation getMine(Long conversationId, LoginEmployee user) {
        return conversationRepository.findByIdAndEmployee_Id(conversationId, user.getEmployeeId())
                .orElseThrow(() -> new NotFoundException(
                        "AGENT_CONVERSATION_NOT_FOUND", "대화를 찾을 수 없습니다. id=" + conversationId));
    }

    private List<Source> readSources(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        return Arrays.asList(JSON.readValue(json, Source[].class));
    }

    private List<ToolCallLog> readToolCalls(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        return Arrays.asList(JSON.readValue(json, ToolCallLog[].class));
    }
}
