package com.teamup.controller;

import com.teamup.auth.UserPrincipal;
import com.teamup.dto.TeamUpDtos.ChatMessageDto;
import com.teamup.dto.TeamUpDtos.ChatMessageRequest;
import com.teamup.service.ChatService;
import jakarta.validation.Valid;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
public class ChatController {

    private final ChatService chatService;
    private final SimpMessagingTemplate messagingTemplate;

    public ChatController(ChatService chatService, SimpMessagingTemplate messagingTemplate) {
        this.chatService = chatService;
        this.messagingTemplate = messagingTemplate;
    }

    @GetMapping("/api/matches/{matchId}/messages")
    public List<ChatMessageDto> getHistory(@PathVariable Long matchId,
                                           @AuthenticationPrincipal UserPrincipal principal) {
        return chatService.getMessages(matchId, principal.getId());
    }

    @PostMapping("/api/matches/{matchId}/messages")
    public ChatMessageDto postMessage(@PathVariable Long matchId,
                                      @Valid @RequestBody ChatMessageRequest req,
                                      @AuthenticationPrincipal UserPrincipal principal) {
        ChatMessageDto saved = chatService.sendMessage(matchId, principal.getId(), req.content());
        messagingTemplate.convertAndSend("/topic/matches/" + matchId + "/chat", saved);
        return saved;
    }

    /**
     * STOMP endpoint: client sends to /app/matches/{id}/chat
     * Broadcasts to /topic/matches/{id}/chat
     */
    @MessageMapping("/matches/{id}/chat")
    public void handleStompChat(@DestinationVariable("id") Long matchId,
                                @Payload ChatMessageRequest req,
                                Principal principal) {
        if (principal instanceof UsernamePasswordAuthenticationToken auth
                && auth.getPrincipal() instanceof UserPrincipal userPrincipal) {
            ChatMessageDto saved = chatService.sendMessage(matchId, userPrincipal.getId(), req.content());
            messagingTemplate.convertAndSend("/topic/matches/" + matchId + "/chat", saved);
        }
    }
}
