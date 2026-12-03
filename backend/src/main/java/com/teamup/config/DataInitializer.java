package com.teamup.config;

import com.teamup.auth.Role;
import com.teamup.auth.User;
import com.teamup.auth.UserRepository;
import com.teamup.model.Event;
import com.teamup.model.Profile;
import com.teamup.model.Team;
import com.teamup.model.TeamMember;
import com.teamup.repository.EventRepository;
import com.teamup.repository.ProfileRepository;
import com.teamup.repository.TeamMemberRepository;
import com.teamup.repository.TeamRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final EventRepository eventRepository;
    private final ProfileRepository profileRepository;
    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final PasswordEncoder passwordEncoder;
    private final boolean seedEnabled;

    public DataInitializer(UserRepository userRepository,
                           EventRepository eventRepository,
                           ProfileRepository profileRepository,
                           TeamRepository teamRepository,
                           TeamMemberRepository teamMemberRepository,
                           PasswordEncoder passwordEncoder,
                           @Value("${teamup.seed.enabled:true}") boolean seedEnabled) {
        this.userRepository = userRepository;
        this.eventRepository = eventRepository;
        this.profileRepository = profileRepository;
        this.teamRepository = teamRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.passwordEncoder = passwordEncoder;
        this.seedEnabled = seedEnabled;
    }

    @Override
    public void run(String... args) {
        if (!seedEnabled || userRepository.count() > 0) {
            return;
        }

        String defaultHash = passwordEncoder.encode("Password123!");

        User admin = userRepository.save(new User("admin@teamup.dev", defaultHash, "Priyanshi (Admin)", Role.ADMIN));
        User akshita = userRepository.save(new User("akshita@teamup.dev", defaultHash, "Akshita Sharma", Role.CAPTAIN));
        User aditya = userRepository.save(new User("aditya@teamup.dev", defaultHash, "Aditya Verma", Role.PARTICIPANT));
        User dev = userRepository.save(new User("dev@teamup.dev", defaultHash, "Dev Patel", Role.PARTICIPANT));
        User maya = userRepository.save(new User("maya@teamup.dev", defaultHash, "Maya Lin", Role.PARTICIPANT));
        User rohan = userRepository.save(new User("rohan@teamup.dev", defaultHash, "Rohan Kulkarni", Role.PARTICIPANT));

        Event e1 = new Event();
        e1.setTitle("HackSprint 2026");
        e1.setDescription("48-hour AI & Cloud Systems Hackathon");
        e1.setTheme("AI & Developer Tools");
        e1.setStartDate(LocalDate.of(2026, 12, 12));
        e1.setEndDate(LocalDate.of(2026, 12, 14));
        e1.setMaxTeamSize(4);
        e1.setCreatedBy(admin.getId());
        e1 = eventRepository.save(e1);

        Event e2 = new Event();
        e2.setTitle("FinTech Forge");
        e2.setDescription("Build next-gen open banking & payment rails");
        e2.setTheme("FinTech & Security");
        e2.setStartDate(LocalDate.of(2027, 1, 16));
        e2.setEndDate(LocalDate.of(2027, 1, 18));
        e2.setMaxTeamSize(3);
        e2.setCreatedBy(admin.getId());
        e2 = eventRepository.save(e2);

        saveProfile(akshita.getId(), e1.getId(), "Akshita Sharma", "Backend & Distributed Systems",
                "Spring Boot, PostgreSQL, and WebSocket architect looking for frontend + ML teammates.",
                "Java,Spring Boot,PostgreSQL,REST API,Docker", "React,TypeScript,UI/UX,Python,ML",
                "Backend", 36, "MORNING,AFTERNOON,EVENING,NIGHT", "https://github.com/akshita-dev", "#6366f1");

        saveProfile(aditya.getId(), e1.getId(), "Aditya Verma", "Frontend & Product Design",
                "Craft fast accessible UIs with React, Tailwind, and Figma prototypes.",
                "React,TypeScript,CSS,Figma,UI/UX", "Java,Spring Boot,PostgreSQL,Docker",
                "Frontend", 32, "MORNING,AFTERNOON,EVENING", "https://github.com/aditya-ui", "#ec4899");

        saveProfile(dev.getId(), e1.getId(), "Dev Patel", "AI/ML & Data Engineer",
                "LLM pipelines, embeddings, and Python FastAPI microservices.",
                "Python,ML,PyTorch,PostgreSQL,FastAPI", "React,Java,Spring Boot,UI/UX",
                "AI/ML", 30, "AFTERNOON,EVENING,NIGHT", "https://github.com/dev-ml", "#10b981");

        saveProfile(maya.getId(), e1.getId(), "Maya Lin", "Full Stack & DevOps",
                "Kubernetes, CI/CD, Node.js, and real-time collaborative apps.",
                "TypeScript,Node.js,Docker,React,PostgreSQL", "ML,UI/UX,Java",
                "Full Stack", 28, "MORNING,AFTERNOON,EVENING", "https://github.com/mayalin", "#f59e0b");

        saveProfile(rohan.getId(), e1.getId(), "Rohan Kulkarni", "Security & Systems",
                "Auth, JWT, threat modeling, and Spring Security specialist.",
                "Java,Spring Security,JWT,PostgreSQL,Linux", "React,Figma,ML",
                "Backend", 24, "EVENING,NIGHT", "https://github.com/rohan-sec", "#0ea5e9");

        Team team = new Team();
        team.setEventId(e1.getId());
        team.setName("ByteBuilders");
        team.setDescription("Building an AI-powered developer onboarding copilot");
        team.setCaptainId(akshita.getId());
        team.setMaxSize(4);
        team = teamRepository.save(team);

        teamMemberRepository.save(new TeamMember(team.getId(), akshita.getId(), e1.getId(), TeamMember.TeamRole.CAPTAIN));
    }

    private void saveProfile(Long userId, Long eventId, String name, String headline, String bio,
                             String skills, String desired, String role, int hours, String slots,
                             String github, String color) {
        Profile p = new Profile();
        p.setUserId(userId);
        p.setEventId(eventId);
        p.setDisplayName(name);
        p.setHeadline(headline);
        p.setBio(bio);
        p.setSkills(skills);
        p.setDesiredSkills(desired);
        p.setPrimaryRole(role);
        p.setAvailabilityHours(hours);
        p.setAvailabilitySlots(slots);
        p.setGithubUrl(github);
        p.setAvatarColor(color);
        profileRepository.save(p);
    }
}
