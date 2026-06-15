package com.tunisianrami.web;

import com.tunisianrami.engine.RuleSet;

/**
 * Room creation payload.
 * <ul>
 *   <li>{@code roundsToPlay} — convenience override (3/5/7).</li>
 *   <li>{@code difficulty} — opening-minimum mode: {@code EASY} (51 fixed),
 *       {@code MEDIUM} (51 then +10/round), {@code HARD} (71 then +10/round).</li>
 *   <li>{@code ruleSet} — full advanced configuration (optional).</li>
 * </ul>
 */
public record CreateRoomRequest(String nickname, Integer roundsToPlay, String difficulty, RuleSet ruleSet) {}
