package com.lighthousefellowship.backend.service.impl;

import com.anthropic.models.messages.StructuredMessageCreateParams;
import com.lighthousefellowship.backend.exception.NoteImportUnavailableException;
import com.lighthousefellowship.backend.service.support.PaperNote;
import com.lighthousefellowship.backend.service.support.PaperPage;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// No network: checks the request and the PaperNote output schema build (the SDK
// validates the schema locally), and that a missing key turns the import off.
class ClaudePaperNoteReaderTest {

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00};
    private static final byte[] PDF = {'%', 'P', 'D', 'F', '-', '1'};

    @Test
    void withoutAnApiKeyTheImportIsUnavailable() {
        ClaudePaperNoteReader reader = new ClaudePaperNoteReader("", "claude-opus-5-5");

        assertThatThrownBy(() -> reader.read(List.of(new PaperPage(JPEG, PaperPage.Kind.JPEG))))
                .isInstanceOf(NoteImportUnavailableException.class)
                .hasMessageContaining("ANTHROPIC_API_KEY");
    }

    @Test
    void buildsAStructuredRequestForPhotosAndPdfs() {
        ClaudePaperNoteReader reader = new ClaudePaperNoteReader("test-key-not-used", "claude-opus-5-5");

        StructuredMessageCreateParams<PaperNote> params = reader.buildParams(List.of(
                new PaperPage(JPEG, PaperPage.Kind.JPEG),
                new PaperPage(PDF, PaperPage.Kind.PDF)));

        String body = params.rawParams()._body().toString();
        assertThat(body).contains("claude-opus-5-5", "image/jpeg", "application/pdf", "json_schema", "high");
    }
}
