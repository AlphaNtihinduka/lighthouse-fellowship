package com.lighthousefellowship.backend.service.support;

import com.fasterxml.jackson.annotation.JsonClassDescription;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.lighthousefellowship.backend.model.enums.BlockType;
import com.lighthousefellowship.backend.model.enums.TextAlign;

import java.util.List;

/**
 * What Claude returns when it reads a photographed or scanned sermon sheet
 * (PaperNoteReader). It is the JSON schema of the structured output, so every field is
 * always present: unused ones are empty strings, empty lists or false. That keeps the
 * schema strict and simple; NoteImportServiceImpl turns it into real NoteBlocks, gives
 * them fresh ids and runs the normal NoteContentValidator.
 */
@JsonClassDescription("A sermon note sheet, transcribed with the handwritten answers")
public record PaperNote(
        @JsonPropertyDescription("The sermon title as printed, without quotes")
        String title,
        @JsonPropertyDescription("The sermon date as YYYY-MM-DD, or an empty string if no date is printed")
        String sermonDate,
        @JsonPropertyDescription("The preacher's name as printed, or an empty string")
        String preacherName,
        @JsonPropertyDescription("The body of the note, top to bottom, front page then back page")
        List<Block> blocks
) {

    public record Block(
            BlockType type,
            @JsonPropertyDescription("HEADING only: true for a numbered main point (I, II, III), else false")
            boolean numbered,
            @JsonPropertyDescription("PARAGRAPH only: CENTER for a centred line, else LEFT")
            TextAlign align,
            @JsonPropertyDescription("SCRIPTURE only: the quoted Bible text, else empty")
            String text,
            @JsonPropertyDescription("SCRIPTURE only: the Bible reference, e.g. 1 Samuel 17:40-47, else empty")
            String reference,
            @JsonPropertyDescription("REFLECTION only: the question or prompt, else empty")
            String prompt,
            @JsonPropertyDescription("HEADING and PARAGRAPH: exactly one line. LIST: one line per numbered item. "
                    + "SCRIPTURE and REFLECTION: empty")
            List<List<Segment>> lines
    ) {
    }

    public record Segment(
            @JsonPropertyDescription("Printed text, or for a blank the handwritten answer (1 to 3 words)")
            String text,
            @JsonPropertyDescription("true if this is a fill-in blank (a printed line with a handwritten answer)")
            boolean blank
    ) {
    }
}
