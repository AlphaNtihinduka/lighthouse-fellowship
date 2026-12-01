package com.lighthousefellowship.backend.unit;

import com.lighthousefellowship.backend.dto.response.NoteImportResponseDTO;
import com.lighthousefellowship.backend.exception.NoteImportValidationException;
import com.lighthousefellowship.backend.model.NoteBlock;
import com.lighthousefellowship.backend.model.NoteSegment;
import com.lighthousefellowship.backend.model.enums.BlockType;
import com.lighthousefellowship.backend.model.enums.TextAlign;
import com.lighthousefellowship.backend.service.PaperNoteReader;
import com.lighthousefellowship.backend.service.impl.NoteImportServiceImpl;
import com.lighthousefellowship.backend.service.support.NoteContentValidator;
import com.lighthousefellowship.backend.service.support.PaperNote;
import com.lighthousefellowship.backend.service.support.PaperPage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NoteImportServiceImplTest {

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x01, 0x02};
    private static final byte[] PDF = {'%', 'P', 'D', 'F', '-', '1', '.', '7'};

    @Mock
    private PaperNoteReader paperNoteReader;

    private NoteImportServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new NoteImportServiceImpl(paperNoteReader, new NoteContentValidator());
    }

    @Test
    void turnsTheSheetIntoAValidDraftWithFreshIds() {
        when(paperNoteReader.read(any())).thenReturn(new PaperNote(
                "Killing Giants", "2026-09-13", "Pastor Joe Benecasa", List.of(
                        block(BlockType.HEADING, true, line(text("Know your "), blank("giant"))),
                        scripture("Then he took his staff in his hand.", "1 Samuel 17:40"),
                        block(BlockType.PARAGRAPH, false, line(text("David was "), blank("not afraid"), text("."))),
                        block(BlockType.LIST, false,
                                line(text("Pray "), blank("first")),
                                line(text("Trust "), blank("God"))),
                        reflection("What giant are you facing?"))));

        NoteImportResponseDTO draft = service.importFromPaper(List.of(file("front.jpg", JPEG), file("back.pdf", PDF)));

        assertThat(draft.title()).isEqualTo("Killing Giants");
        assertThat(draft.sermonDate()).isEqualTo(LocalDate.of(2026, 9, 13));
        assertThat(draft.preacherName()).isEqualTo("Pastor Joe Benecasa");
        assertThat(draft.warnings()).isEmpty();
        assertThat(draft.blocks()).extracting(NoteBlock::type).containsExactly(
                BlockType.HEADING, BlockType.SCRIPTURE, BlockType.PARAGRAPH, BlockType.LIST, BlockType.REFLECTION);
        assertThat(draft.blocks()).allSatisfy(block -> assertThat(block.id()).matches("b-[a-z0-9]{10}"));

        NoteBlock heading = draft.blocks().get(0);
        assertThat(heading.numbered()).isTrue();
        assertThat(heading.segments().get(1).blankId()).matches("k-[a-z0-9]{10}");
        assertThat(heading.segments().get(1).answer()).isEqualTo("giant");
        assertThat(draft.blocks().get(1).reference()).isEqualTo("1 Samuel 17:40");
        assertThat(draft.blocks().get(2).align()).isEqualTo(TextAlign.LEFT);
        assertThat(draft.blocks().get(3).items()).hasSize(2);
        assertThat(draft.blocks().get(4).prompt()).isEqualTo("What giant are you facing?");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<PaperPage>> pages = ArgumentCaptor.forClass(List.class);
        verify(paperNoteReader).read(pages.capture());
        assertThat(pages.getValue()).extracting(PaperPage::kind)
                .containsExactly(PaperPage.Kind.JPEG, PaperPage.Kind.PDF);
    }

    @Test
    void anUnreadableBlankIsKeptAsAQuestionMarkWithAWarning() {
        when(paperNoteReader.read(any())).thenReturn(sheet(
                block(BlockType.PARAGRAPH, false, line(text("God is "), blank("?"), text(" and "), blank(" ")))));

        NoteImportResponseDTO draft = service.importFromPaper(List.of(file("front.jpg", JPEG)));

        List<NoteSegment> segments = draft.blocks().get(0).segments();
        assertThat(segments.get(1).answer()).isEqualTo("?");
        assertThat(segments.get(3).answer()).isEqualTo("?");
        assertThat(draft.warnings()).anyMatch(warning -> warning.startsWith("2 blanks could not be read"));
    }

    @Test
    void anAnswerLongerThanThreeWordsBecomesText() {
        when(paperNoteReader.read(any())).thenReturn(sheet(
                block(BlockType.PARAGRAPH, false, line(text("He "), blank("overcame all of these attacks")))));

        NoteImportResponseDTO draft = service.importFromPaper(List.of(file("front.jpg", JPEG)));

        assertThat(draft.blocks().get(0).segments()).extracting(NoteSegment::blankId).containsOnlyNulls();
        assertThat(draft.warnings()).anyMatch(warning -> warning.contains("longer than 3 words"));
    }

    @Test
    void aDateThatIsNotASundayIsLeftEmptyWithAWarning() {
        when(paperNoteReader.read(any())).thenReturn(new PaperNote("Title", "2026-09-14", "", List.of(
                block(BlockType.PARAGRAPH, false, line(text("Hello"))))));

        NoteImportResponseDTO draft = service.importFromPaper(List.of(file("front.jpg", JPEG)));

        assertThat(draft.sermonDate()).isNull();
        assertThat(draft.preacherName()).isNull();
        assertThat(draft.warnings()).anyMatch(warning -> warning.contains("is not a Sunday"));
    }

    @Test
    void emptyBlocksAreDropped() {
        when(paperNoteReader.read(any())).thenReturn(sheet(
                block(BlockType.HEADING, false, line(text("   "))),
                block(BlockType.LIST, false),
                scripture("", "John 3:16"),
                reflection(""),
                block(BlockType.PARAGRAPH, false, line(text("Kept")))));

        NoteImportResponseDTO draft = service.importFromPaper(List.of(file("front.jpg", JPEG)));

        assertThat(draft.blocks()).hasSize(1);
        assertThat(draft.blocks().get(0).segments().get(0).text()).isEqualTo("Kept");
    }

    @Test
    void rejectsMissingWrongOrTooManyFilesBeforeReading() {
        assertThatThrownBy(() -> service.importFromPaper(List.of()))
                .isInstanceOf(NoteImportValidationException.class);
        assertThatThrownBy(() -> service.importFromPaper(List.of(file("notes.txt", "hello".getBytes()))))
                .isInstanceOf(NoteImportValidationException.class)
                .hasMessageContaining("JPEG, PNG or WebP");
        assertThatThrownBy(() -> service.importFromPaper(Collections.nCopies(5, file("page.jpg", JPEG))))
                .isInstanceOf(NoteImportValidationException.class)
                .hasMessageContaining("at most 4");

        byte[] bigPhoto = new byte[5 * 1024 * 1024 + 1];
        System.arraycopy(JPEG, 0, bigPhoto, 0, JPEG.length);
        assertThatThrownBy(() -> service.importFromPaper(List.of(file("big.jpg", bigPhoto))))
                .isInstanceOf(NoteImportValidationException.class)
                .hasMessageContaining("5 MB");

        verify(paperNoteReader, never()).read(any());
    }

    private static MultipartFile file(String name, byte[] bytes) {
        return new MockMultipartFile("files", name, "application/octet-stream", bytes);
    }

    private static PaperNote sheet(PaperNote.Block... blocks) {
        return new PaperNote("Title", "2026-09-13", "", List.of(blocks));
    }

    @SafeVarargs
    private static PaperNote.Block block(BlockType type, boolean numbered, List<PaperNote.Segment>... lines) {
        return new PaperNote.Block(type, numbered, TextAlign.LEFT, "", "", "", List.of(lines));
    }

    private static PaperNote.Block scripture(String text, String reference) {
        return new PaperNote.Block(BlockType.SCRIPTURE, false, TextAlign.LEFT, text, reference, "", List.of());
    }

    private static PaperNote.Block reflection(String prompt) {
        return new PaperNote.Block(BlockType.REFLECTION, false, TextAlign.LEFT, "", "", prompt, List.of());
    }

    private static List<PaperNote.Segment> line(PaperNote.Segment... segments) {
        return List.of(segments);
    }

    private static PaperNote.Segment text(String text) {
        return new PaperNote.Segment(text, false);
    }

    private static PaperNote.Segment blank(String answer) {
        return new PaperNote.Segment(answer, true);
    }
}
