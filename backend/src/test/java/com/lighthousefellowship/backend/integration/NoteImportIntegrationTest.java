package com.lighthousefellowship.backend.integration;

import com.lighthousefellowship.backend.exception.NoteImportUnavailableException;
import com.lighthousefellowship.backend.model.enums.BlockType;
import com.lighthousefellowship.backend.model.enums.TextAlign;
import com.lighthousefellowship.backend.service.support.PaperNote;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class NoteImportIntegrationTest extends BaseIntegrationTest {

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x01};
    private static final MockMultipartFile PHOTO = new MockMultipartFile("files", "front.jpg", "image/jpeg", JPEG);

    @Test
    void importRequiresAnAdmin() throws Exception {
        mockMvc.perform(multipart("/api/admin/notes/import").file(PHOTO))
                .andExpect(status().isUnauthorized());
        verify(paperNoteReader, never()).read(any());
    }

    @Test
    void importReturnsADraftAndSavesNothing() throws Exception {
        when(paperNoteReader.read(any())).thenReturn(new PaperNote("Killing Giants", "2026-09-13", "", List.of(
                new PaperNote.Block(BlockType.PARAGRAPH, false, TextAlign.LEFT, "", "", "", List.of(List.of(
                        new PaperNote.Segment("David was ", false),
                        new PaperNote.Segment("not afraid", true)))))));

        mockMvc.perform(multipart("/api/admin/notes/import").file(PHOTO).header("Authorization", adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Killing Giants"))
                .andExpect(jsonPath("$.sermonDate").value("2026-09-13"))
                .andExpect(jsonPath("$.preacherName").doesNotExist())
                .andExpect(jsonPath("$.blocks[0].type").value("PARAGRAPH"))
                .andExpect(jsonPath("$.blocks[0].segments[1].answer").value("not afraid"))
                .andExpect(jsonPath("$.warnings").isEmpty());

        assertThat(sermonNoteRepository.count()).isZero();
    }

    @Test
    void aFileThatIsNotAPhotoOrPdfIsRejected() throws Exception {
        MockMultipartFile text = new MockMultipartFile("files", "notes.txt", "text/plain", "hello".getBytes());

        mockMvc.perform(multipart("/api/admin/notes/import").file(text).header("Authorization", adminToken()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Each file must be a JPEG, PNG or WebP photo, or a PDF"));
        verify(paperNoteReader, never()).read(any());
    }

    @Test
    void withoutAnApiKeyTheImportAnswers503() throws Exception {
        when(paperNoteReader.read(any())).thenThrow(new NoteImportUnavailableException("Import from paper is not set up"));

        mockMvc.perform(multipart("/api/admin/notes/import").file(PHOTO).header("Authorization", adminToken()))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("Import from paper is not set up"));
    }
}
