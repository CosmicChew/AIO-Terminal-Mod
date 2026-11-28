package com.cosmicchew.terminalmod.security;

import java.util.UUID;

public record AccessEntry(UUID playerUuid, String playerName, AccessRole role) {
}
