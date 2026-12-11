package com.pydlove.workcove.development.infrastructure.persistence;

import com.pydlove.workcove.development.domain.model.ManagedServer;
import com.pydlove.workcove.development.domain.model.ServerInventory;

final class ManagedServerDataMapper {

    private ManagedServerDataMapper() {
    }

    static ManagedServer toDomain(ManagedServerData data) {
        return ManagedServer.restore(
                data.getId(),
                data.getOwnerId(),
                data.getWorkspaceId(),
                data.getName(),
                data.getHost(),
                data.getPort(),
                data.getUsername(),
                data.getPasswordCiphertext(),
                data.getHostKeyAlgorithm(),
                data.getHostKeyFingerprint(),
                data.getHostKeyPublicKey(),
                data.getInventoryProbedAt() == null
                        ? null
                        : new ServerInventory(
                                data.getInventoryOperatingSystem(),
                                data.getInventoryArchitecture(),
                                data.getInventoryCpuModel(),
                                data.getInventoryCpuCores() == null
                                        ? 0
                                        : data.getInventoryCpuCores(),
                                data.getInventoryMemoryBytes() == null
                                        ? 0
                                        : data.getInventoryMemoryBytes(),
                                data.getInventoryDiskBytes() == null
                                        ? 0
                                        : data.getInventoryDiskBytes(),
                                data.getInventoryProbedAt()),
                data.getCreatedAt(),
                data.getUpdatedAt());
    }

    static ManagedServerData toData(ManagedServer server) {
        ManagedServerData data = new ManagedServerData();
        data.setId(server.getId());
        data.setOwnerId(server.getOwnerId());
        data.setWorkspaceId(server.getWorkspaceId());
        data.setName(server.getName());
        data.setHost(server.getHost());
        data.setPort(server.getPort());
        data.setUsername(server.getUsername());
        data.setPasswordCiphertext(server.getPasswordCiphertext());
        data.setHostKeyAlgorithm(server.getHostKeyAlgorithm());
        data.setHostKeyFingerprint(server.getHostKeyFingerprint());
        data.setHostKeyPublicKey(server.getHostKeyPublicKey());
        ServerInventory inventory = server.getInventory();
        data.setInventoryOperatingSystem(
                inventory == null ? null : inventory.operatingSystem());
        data.setInventoryArchitecture(
                inventory == null ? null : inventory.architecture());
        data.setInventoryCpuModel(
                inventory == null ? null : inventory.cpuModel());
        data.setInventoryCpuCores(
                inventory == null ? null : inventory.cpuCores());
        data.setInventoryMemoryBytes(
                inventory == null ? null : inventory.memoryBytes());
        data.setInventoryDiskBytes(
                inventory == null ? null : inventory.diskBytes());
        data.setInventoryProbedAt(
                inventory == null ? null : inventory.probedAt());
        data.setCreatedAt(server.getCreatedAt());
        data.setUpdatedAt(server.getUpdatedAt());
        return data;
    }
}
