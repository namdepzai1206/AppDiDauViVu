package com.didauvivu.dto.checklist;

import com.didauvivu.entity.ChecklistItemEntity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class ChecklistDtos {

    private ChecklistDtos() {}

    public record CreateChecklistRequest(
            @NotBlank @Size(max = 200) String itemName
    ) {}

    public record ChecklistItemResponse(
            Long id,
            Long tripId,
            String itemName,
            boolean checked
    ) {
        public static ChecklistItemResponse from(ChecklistItemEntity e) {
            return new ChecklistItemResponse(e.getId(), e.getTripId(), e.getItemName(), e.isChecked());
        }
    }
}
