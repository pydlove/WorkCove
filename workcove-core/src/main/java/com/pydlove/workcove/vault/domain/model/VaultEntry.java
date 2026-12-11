package com.pydlove.workcove.vault.domain.model;

import java.time.Instant;
import java.util.List;

public record VaultEntry(
        Long id,
        long ownerId,
        String workspaceId,
        String name,
        String username,
        String passwordCiphertext,
        List<String> urls,
        String category,
        String notes,
        Instant createdAt,
        Instant updatedAt
) {
    public VaultEntry {
        urls = urls == null ? List.of() : List.copyOf(urls);
    }
}
