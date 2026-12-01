package com.lighthousefellowship.backend.mapper;

import com.lighthousefellowship.backend.dto.response.TesterSignupResponseDTO;
import com.lighthousefellowship.backend.model.TesterSignup;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface TesterSignupMapper {

    TesterSignupResponseDTO toResponse(TesterSignup testerSignup);
}
