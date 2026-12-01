package com.lighthousefellowship.backend.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@AllArgsConstructor
@NoArgsConstructor
@Data
public class TesterInvitedRequestDTO {

    @NotNull
    private Boolean invited;
}
