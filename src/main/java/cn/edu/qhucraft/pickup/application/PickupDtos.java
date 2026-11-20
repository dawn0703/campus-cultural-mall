package cn.edu.qhucraft.pickup.application;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;

public final class PickupDtos {

    private PickupDtos() {
    }

    public record PointView(Long id, String name, String address, String status) {
    }

    public record SlotView(Long id, Long pointId, OffsetDateTime startsAt, OffsetDateTime endsAt,
                           int capacity, int bookedCount, String status) {
    }

    public record LockedSlot(long id, long pointId, LocalDateTime startsAt, LocalDateTime endsAt,
                             int capacity, int bookedCount, String status) {
    }

    public record PointWrite(@NotBlank String name, @NotBlank String address, String openingNote) {
    }

    public record SlotWrite(@NotNull OffsetDateTime startsAt, @NotNull OffsetDateTime endsAt,
                            @Min(1) int capacity) {
    }

    public record PointUpdate(String name, String address, String openingNote, String status) {
    }

    public record SlotUpdate(@Min(1) int capacity, String status) {
    }
}
