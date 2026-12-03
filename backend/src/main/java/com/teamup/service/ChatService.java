package com.teamup.service;

import com.teamup.auth.User;
import com.teamup.auth.UserRepository;
import com.teamup.dto.TeamUpDtos.ChatMessageDto;
import com.teamup.model.Match;
import com.teamup.model.Message;
import com.teamup.repository.BlockRepository;
import com.teamup.repository.MatchRepository;
import com.teamup.repository.MessageRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ChatService {

    private final MatchRepository matchRepository;
    private final MessageRepository messageRepository;
    private final UserRepository userRepository;
    private final BlockRepository blockRepository;

    public ChatService(MatchRepository matchRepository,
                       MessageRepository messageRepository,
                       UserRepository userRepository,
                       BlockRepository blockRepository) {
        this.matchRepository = matchRepository;
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
        this.blockRepository = blockRepository;
    }

    @Transactional(readOnly = true)
    public List<ChatMessageDto> getMessages(Long matchId, Long requesterId) {
        Match match = verifyAccess(matchId, requesterId);
        List<Message> messages = messageRepository.findByMatchIdOrderBySentAtAsc(match.getId());

        Map<Long, String> names = userRepository.findAllById(
                List.of(match.getUserAId(), match.getUserBId())
        ).stream().collect(Collectors.toMap(User::getId, User::getFullName));

        return messages.stream()
                .map(m -> new ChatMessageDto(
                        m.getId(),
                        m.getMatchId(),
                        m.getSenderId(),
                        names.getOrDefault(m.getSenderId(), "User #" + m.getSenderId()),
                        m.getContent(),
                        m.getSentAt()
                ))
                .toList();
    }

    @Transactional
    public ChatMessageDto sendMessage(Long matchId, Long senderId, String content) {
        if (content == null || content.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message content cannot be empty");
        }
        Match match = verifyAccess(matchId, senderId);
        Message saved = messageRepository.save(new Message(match.getId(), senderId, content.trim()));
        String senderName = userRepository.findById(senderId)
                .map(User::getFullName)
                .orElse("User #" + senderId);

        return new ChatMessageDto(
                saved.getId(),
                saved.getMatchId(),
                saved.getSenderId(),
                senderName,
                saved.getContent(),
                saved.getSentAt()
        );
    }

    private Match verifyAccess(Long matchId, Long userId) {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Match not found"));
        if (!match.involves(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not a participant in this match");
        }
        Long peerId = match.otherUser(userId);
        if (blockRepository.isBlockedEitherWay(userId, peerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Chat disabled due to user block");
        }
        return match;
    }
}
