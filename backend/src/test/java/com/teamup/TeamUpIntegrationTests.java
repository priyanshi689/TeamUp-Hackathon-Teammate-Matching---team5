package com.teamup;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamup.auth.Role;
import com.teamup.auth.User;
import com.teamup.auth.UserRepository;
import com.teamup.model.Event;
import com.teamup.repository.EventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class TeamUpIntegrationTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private EventRepository eventRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Event event;

    @BeforeEach
    void setup() {
        if (eventRepository.count() == 0) {
            Event e = new Event();
            e.setTitle("TestHack 2026");
            e.setDescription("Integration Test Hackathon");
            e.setTheme("Systems");
            e.setStartDate(LocalDate.now());
            e.setEndDate(LocalDate.now().plusDays(2));
            e.setMaxTeamSize(4);
            event = eventRepository.save(e);
        } else {
            event = eventRepository.findAll().get(0);
        }
    }

    private String registerAndGetToken(String email, String name, Role role) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "email", email,
                "password", "Password123!",
                "fullName", name,
                "role", role.name()
        ));
        MvcResult res = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("token").asText();
    }

    private Long extractUserId(String token) throws Exception {
        MvcResult res = mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void mutualLikesCreateExactlyOneMatchAndAllowChat() throws Exception {
        String t1 = registerAndGetToken("alice.match@teamup.dev", "Alice", Role.PARTICIPANT);
        String t2 = registerAndGetToken("bob.match@teamup.dev", "Bob", Role.PARTICIPANT);
        Long u1 = extractUserId(t1);
        Long u2 = extractUserId(t2);

        // Create complementary profiles
        mockMvc.perform(put("/api/events/" + event.getId() + "/profiles/me")
                        .header("Authorization", "Bearer " + t1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "displayName", "Alice",
                                "skills", "Java,Spring Boot",
                                "desiredSkills", "React,Figma",
                                "primaryRole", "Backend",
                                "availabilityHours", 30,
                                "availabilitySlots", "MORNING,EVENING"
                        ))))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/events/" + event.getId() + "/profiles/me")
                        .header("Authorization", "Bearer " + t2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "displayName", "Bob",
                                "skills", "React,Figma",
                                "desiredSkills", "Java,Spring Boot",
                                "primaryRole", "Frontend",
                                "availabilityHours", 30,
                                "availabilitySlots", "MORNING,EVENING"
                        ))))
                .andExpect(status().isOk());

        // Ranked candidates should include explanation
        MvcResult candRes = mockMvc.perform(get("/api/events/" + event.getId() + "/candidates")
                        .header("Authorization", "Bearer " + t1))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode cands = objectMapper.readTree(candRes.getResponse().getContentAsString());
        assertThat(cands.isArray()).isTrue();
        assertThat(cands.toString()).contains("Brings React, Figma");

        // Alice likes Bob -> not matched yet
        MvcResult s1 = mockMvc.perform(post("/api/swipes")
                        .header("Authorization", "Bearer " + t1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "eventId", event.getId(),
                                "targetUserId", u2,
                                "direction", "LIKE"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(s1.getResponse().getContentAsString()).get("matched").asBoolean()).isFalse();

        // Bob likes Alice -> matched!
        MvcResult s2 = mockMvc.perform(post("/api/swipes")
                        .header("Authorization", "Bearer " + t2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "eventId", event.getId(),
                                "targetUserId", u1,
                                "direction", "LIKE"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode s2Json = objectMapper.readTree(s2.getResponse().getContentAsString());
        assertThat(s2Json.get("matched").asBoolean()).isTrue();
        long matchId = s2Json.get("matchId").asLong();

        // Both see exactly 1 match for this pair
        MvcResult m1 = mockMvc.perform(get("/api/matches?eventId=" + event.getId())
                        .header("Authorization", "Bearer " + t1))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(m1.getResponse().getContentAsString()).size()).isEqualTo(1);

        // Exchange chat messages
        mockMvc.perform(post("/api/matches/" + matchId + "/messages")
                        .header("Authorization", "Bearer " + t1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Hey Bob, want to team up?\"}"))
                .andExpect(status().isOk());

        MvcResult chatHist = mockMvc.perform(get("/api/matches/" + matchId + "/messages")
                        .header("Authorization", "Bearer " + t2))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(chatHist.getResponse().getContentAsString()).contains("Hey Bob, want to team up?");
    }

    @Test
    void concurrentInvitationsCannotOverfillTeamAndCaptainCanTransfer() throws Exception {
        String capToken = registerAndGetToken("cap.conc@teamup.dev", "Captain", Role.CAPTAIN);
        String u1Token = registerAndGetToken("u1.conc@teamup.dev", "Member One", Role.PARTICIPANT);
        String u2Token = registerAndGetToken("u2.conc@teamup.dev", "Member Two", Role.PARTICIPANT);
        Long u1Id = extractUserId(u1Token);
        Long u2Id = extractUserId(u2Token);

        // Create team with maxSize = 2 (captain occupies 1 slot, only 1 slot remains)
        MvcResult teamRes = mockMvc.perform(post("/api/teams")
                        .header("Authorization", "Bearer " + capToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "eventId", event.getId(),
                                "name", "AtomicSquad-" + System.nanoTime(),
                                "description", "Testing concurrency",
                                "maxSize", 2
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long teamId = objectMapper.readTree(teamRes.getResponse().getContentAsString()).get("id").asLong();

        // Captain invites both u1 and u2
        MvcResult inv1Res = mockMvc.perform(post("/api/teams/" + teamId + "/invitations")
                        .header("Authorization", "Bearer " + capToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("inviteeId", u1Id, "message", "Join us"))))
                .andExpect(status().isCreated())
                .andReturn();
        long inv1Id = objectMapper.readTree(inv1Res.getResponse().getContentAsString()).get("id").asLong();

        MvcResult inv2Res = mockMvc.perform(post("/api/teams/" + teamId + "/invitations")
                        .header("Authorization", "Bearer " + capToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("inviteeId", u2Id, "message", "Join us"))))
                .andExpect(status().isCreated())
                .andReturn();
        long inv2Id = objectMapper.readTree(inv2Res.getResponse().getContentAsString()).get("id").asLong();

        // Fire both accept calls concurrently!
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        Callable<Integer> accept1 = () -> {
            ready.countDown();
            start.await();
            return mockMvc.perform(post("/api/invitations/" + inv1Id + "/accept")
                            .header("Authorization", "Bearer " + u1Token))
                    .andReturn().getResponse().getStatus();
        };
        Callable<Integer> accept2 = () -> {
            ready.countDown();
            start.await();
            return mockMvc.perform(post("/api/invitations/" + inv2Id + "/accept")
                            .header("Authorization", "Bearer " + u2Token))
                    .andReturn().getResponse().getStatus();
        };

        Future<Integer> f1 = pool.submit(accept1);
        Future<Integer> f2 = pool.submit(accept2);
        ready.await();
        start.countDown();

        List<Integer> statuses = List.of(f1.get(), f2.get());
        pool.shutdown();

        long okCount = statuses.stream().filter(s -> s == 200).count();
        long conflictCount = statuses.stream().filter(s -> s == 409).count();
        assertThat(okCount).isEqualTo(1);
        assertThat(conflictCount).isEqualTo(1);

        // Verify team size is strictly 2
        MvcResult finalTeam = mockMvc.perform(get("/api/teams/" + teamId)
                        .header("Authorization", "Bearer " + capToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode teamJson = objectMapper.readTree(finalTeam.getResponse().getContentAsString());
        assertThat(teamJson.get("currentSize").asInt()).isEqualTo(2);

        // Determine who joined and transfer captaincy to them
        long winnerId = statuses.get(0) == 200 ? u1Id : u2Id;
        MvcResult transferRes = mockMvc.perform(post("/api/teams/" + teamId + "/transfer-captain")
                        .header("Authorization", "Bearer " + capToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("newCaptainUserId", winnerId))))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(transferRes.getResponse().getContentAsString()).get("captainId").asLong())
                .isEqualTo(winnerId);
    }

    @Test
    void blockAndReportControlsWork() throws Exception {
        User admin = new User("admin.test@teamup.dev", passwordEncoder.encode("Password123!"), "Admin", Role.ADMIN);
        userRepository.save(admin);
        MvcResult adminLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin.test@teamup.dev\",\"password\":\"Password123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString()).get("token").asText();

        String t1 = registerAndGetToken("reporter@teamup.dev", "Reporter", Role.PARTICIPANT);
        String t2 = registerAndGetToken("badactor@teamup.dev", "Bad Actor", Role.PARTICIPANT);
        Long badId = extractUserId(t2);

        // Block
        mockMvc.perform(post("/api/safety/block")
                        .header("Authorization", "Bearer " + t1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("targetUserId", badId))))
                .andExpect(status().isCreated());

        // Report
        mockMvc.perform(post("/api/safety/report")
                        .header("Authorization", "Bearer " + t1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "reportedUserId", badId,
                                "eventId", event.getId(),
                                "reason", "Spam",
                                "details", "Repeated unsolicited messages"
                        ))))
                .andExpect(status().isCreated());

        // Admin sees the report and suspends the account
        MvcResult reports = mockMvc.perform(get("/api/admin/reports")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(reports.getResponse().getContentAsString()).contains("Spam");

        mockMvc.perform(patch("/api/admin/users/" + badId + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":false}"))
                .andExpect(status().isNoContent());

        // Suspended user cannot access protected APIs
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + t2))
                .andExpect(status().isForbidden());

        // Unblock user
        mockMvc.perform(delete("/api/safety/block/" + badId)
                        .header("Authorization", "Bearer " + t1))
                .andExpect(status().isNoContent());
        MvcResult blocks = mockMvc.perform(get("/api/safety/blocks")
                        .header("Authorization", "Bearer " + t1))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(blocks.getResponse().getContentAsString()).size()).isEqualTo(0);
    }

    @Test
    void leaveTeamAndCancelInvitationWork() throws Exception {
        String capToken = registerAndGetToken("cap.leave@teamup.dev", "Captain Leave", Role.CAPTAIN);
        String memToken = registerAndGetToken("mem.leave@teamup.dev", "Member Leave", Role.PARTICIPANT);
        String invToken = registerAndGetToken("inv.cancel@teamup.dev", "Invitee Cancel", Role.PARTICIPANT);
        Long memId = extractUserId(memToken);
        Long invId = extractUserId(invToken);

        MvcResult teamRes = mockMvc.perform(post("/api/teams")
                        .header("Authorization", "Bearer " + capToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "eventId", event.getId(),
                                "name", "LeaveSquad-" + System.nanoTime(),
                                "maxSize", 4
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long teamId = objectMapper.readTree(teamRes.getResponse().getContentAsString()).get("id").asLong();

        // Invite two users; mem accepts, inv is cancelled by captain
        MvcResult inv1 = mockMvc.perform(post("/api/teams/" + teamId + "/invitations")
                        .header("Authorization", "Bearer " + capToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("inviteeId", memId))))
                .andExpect(status().isCreated())
                .andReturn();
        long inv1Id = objectMapper.readTree(inv1.getResponse().getContentAsString()).get("id").asLong();

        MvcResult inv2 = mockMvc.perform(post("/api/teams/" + teamId + "/invitations")
                        .header("Authorization", "Bearer " + capToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("inviteeId", invId))))
                .andExpect(status().isCreated())
                .andReturn();
        long inv2Id = objectMapper.readTree(inv2.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/invitations/" + inv1Id + "/accept")
                        .header("Authorization", "Bearer " + memToken))
                .andExpect(status().isOk());

        // Captain cancels inv2
        MvcResult cancelled = mockMvc.perform(post("/api/invitations/" + inv2Id + "/cancel")
                        .header("Authorization", "Bearer " + capToken))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(cancelled.getResponse().getContentAsString()).get("status").asText())
                .isEqualTo("CANCELLED");

        // Captain cannot leave while another member is still in the team
        mockMvc.perform(post("/api/teams/" + teamId + "/leave")
                        .header("Authorization", "Bearer " + capToken))
                .andExpect(status().isConflict());

        // Member leaves cleanly
        mockMvc.perform(post("/api/teams/" + teamId + "/leave")
                        .header("Authorization", "Bearer " + memToken))
                .andExpect(status().isNoContent());

        // Now solo captain can leave (dissolving the team)
        mockMvc.perform(post("/api/teams/" + teamId + "/leave")
                        .header("Authorization", "Bearer " + capToken))
                .andExpect(status().isNoContent());
    }
}
