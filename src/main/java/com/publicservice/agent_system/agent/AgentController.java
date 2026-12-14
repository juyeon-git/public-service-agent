package com.publicservice.agent_system.agent;

import com.publicservice.agent_system.agent.conversation.AgentConversationResponse;
import com.publicservice.agent_system.agent.conversation.AgentConversationService;
import com.publicservice.agent_system.agent.conversation.AgentMessageResponse;
import com.publicservice.agent_system.auth.LoginEmployee;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/agent")
@RequiredArgsConstructor
public class AgentController {

    private final AgentService agentService;
    private final AgentConversationService conversationService;

    /** 질문하기 (conversationId가 없으면 새 대화방을 만든다) */
    @PostMapping("/chat")
    public AgentChatResponse chat(@Valid @RequestBody AgentChatRequest request,
                                  @AuthenticationPrincipal LoginEmployee loginEmployee) {
        return agentService.chat(request, loginEmployee);
    }

    /** 내 대화 목록 (최근 30개) */
    @GetMapping("/conversations")
    public List<AgentConversationResponse> getConversations(@AuthenticationPrincipal LoginEmployee loginEmployee) {
        return conversationService.findMine(loginEmployee);
    }

    /** 대화 내용 */
    @GetMapping("/conversations/{id}/messages")
    public List<AgentMessageResponse> getMessages(@PathVariable Long id,
                                                  @AuthenticationPrincipal LoginEmployee loginEmployee) {
        return conversationService.findMessages(id, loginEmployee);
    }

    /** 대화 삭제 → 204 No Content */
    @DeleteMapping("/conversations/{id}")
    public ResponseEntity<Void> deleteConversation(@PathVariable Long id,
                                                   @AuthenticationPrincipal LoginEmployee loginEmployee) {
        conversationService.delete(id, loginEmployee);
        return ResponseEntity.noContent().build();
    }
}
