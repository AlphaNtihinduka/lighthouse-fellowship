package com.lighthousefellowship.backend.dto.response;

import com.lighthousefellowship.backend.model.NoteBlock;

import java.time.LocalDate;
import java.util.List;

// A draft read from a paper sheet, in the same shape as a note's editable fields.
// sermonDate is null when none was printed or it is not a Sunday; warnings say what
// the admin should check (they are also why a field was left empty).
public record NoteImportResponseDTO(
        String title,
        LocalDate sermonDate,
        String preacherName,
        List<NoteBlock> blocks,
        List<String> warnings
) {
}
