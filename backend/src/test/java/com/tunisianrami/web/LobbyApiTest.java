package com.tunisianrami.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class LobbyApiTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper om;

    private JsonNode createRoom(String hostNickname) throws Exception {
        MvcResult res = mvc.perform(post("/api/rooms")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":\"" + hostNickname + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.roomId", not(emptyString())))
                .andExpect(jsonPath("$.playerToken", not(emptyString())))
                .andReturn();
        return om.readTree(res.getResponse().getContentAsString());
    }

    private JsonNode joinRoom(String roomId, String nickname) throws Exception {
        MvcResult res = mvc.perform(post("/api/rooms/" + roomId + "/join")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":\"" + nickname + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return om.readTree(res.getResponse().getContentAsString());
    }

    @Test
    void createRoomReturnsIdAndHostToken() throws Exception {
        JsonNode body = createRoom("Alice");
        assertNotNull(body.get("roomId").asText());
        assertNotNull(body.get("playerId").asText());
        assertNotNull(body.get("playerToken").asText());
    }

    @Test
    void roomViewListsHostAndDefaultRuleSet() throws Exception {
        JsonNode body = createRoom("Alice");
        String roomId = body.get("roomId").asText();

        mvc.perform(get("/api/rooms/" + roomId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(roomId)))
                .andExpect(jsonPath("$.status", is("LOBBY")))
                .andExpect(jsonPath("$.players.length()", is(1)))
                .andExpect(jsonPath("$.players[0].nickname", is("Alice")))
                .andExpect(jsonPath("$.ruleSet.openingMinimum", is(51)))
                .andExpect(jsonPath("$.ruleSet.handSize", is(14)))
                .andExpect(jsonPath("$.maxPlayers", is(4)));
    }

    @Test
    void joinAddsPlayerAndIssuesNewToken() throws Exception {
        JsonNode hostBody = createRoom("Alice");
        String roomId = hostBody.get("roomId").asText();
        String hostToken = hostBody.get("playerToken").asText();

        JsonNode joined = joinRoom(roomId, "Bob");
        assertEquals(roomId, joined.get("roomId").asText());
        assertEquals(false, joined.get("playerToken").asText().equals(hostToken));

        mvc.perform(get("/api/rooms/" + roomId))
                .andExpect(jsonPath("$.players.length()", is(2)))
                .andExpect(jsonPath("$.players[*].nickname", containsInAnyOrder("Alice", "Bob")));
    }

    @Test
    void unknownRoomReturns404() throws Exception {
        mvc.perform(get("/api/rooms/ZZZZZZ"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error", containsString("not found")));
    }

    @Test
    void joinWithDuplicateNicknameReturns409() throws Exception {
        String roomId = createRoom("Alice").get("roomId").asText();
        mvc.perform(post("/api/rooms/" + roomId + "/join")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":\"alice\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error", containsString("taken")));
    }

    @Test
    void creatingRoomWithoutNicknameReturns409() throws Exception {
        mvc.perform(post("/api/rooms")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":\"\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void joinFullRoomReturns409() throws Exception {
        String roomId = createRoom("Alice").get("roomId").asText();
        joinRoom(roomId, "Bob");
        joinRoom(roomId, "Carol");
        joinRoom(roomId, "Dave");
        mvc.perform(post("/api/rooms/" + roomId + "/join")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":\"Eve\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error", containsString("full")));
    }

    @Test
    void hostCanStartWithTwoPlayers() throws Exception {
        JsonNode hostBody = createRoom("Alice");
        String roomId = hostBody.get("roomId").asText();
        String hostToken = hostBody.get("playerToken").asText();
        joinRoom(roomId, "Bob");

        mvc.perform(post("/api/rooms/" + roomId + "/start")
                        .header("X-Player-Token", hostToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("IN_GAME")))
                .andExpect(jsonPath("$.players[*].handSize", everyItem(is(14))));
    }

    @Test
    void nonHostCannotStart() throws Exception {
        JsonNode hostBody = createRoom("Alice");
        String roomId = hostBody.get("roomId").asText();
        JsonNode bob = joinRoom(roomId, "Bob");
        String bobToken = bob.get("playerToken").asText();

        mvc.perform(post("/api/rooms/" + roomId + "/start")
                        .header("X-Player-Token", bobToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error", containsString("host")));
    }

    @Test
    void startWithOnlyHostReturns409() throws Exception {
        JsonNode hostBody = createRoom("Alice");
        String roomId = hostBody.get("roomId").asText();
        String hostToken = hostBody.get("playerToken").asText();

        mvc.perform(post("/api/rooms/" + roomId + "/start")
                        .header("X-Player-Token", hostToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error", containsString("at least")));
    }

    @Test
    void cannotJoinAfterStart() throws Exception {
        JsonNode hostBody = createRoom("Alice");
        String roomId = hostBody.get("roomId").asText();
        String hostToken = hostBody.get("playerToken").asText();
        joinRoom(roomId, "Bob");
        mvc.perform(post("/api/rooms/" + roomId + "/start")
                .header("X-Player-Token", hostToken))
                .andExpect(status().isOk());

        mvc.perform(post("/api/rooms/" + roomId + "/join")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":\"Late\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error", containsString("accepting")));
    }
}
