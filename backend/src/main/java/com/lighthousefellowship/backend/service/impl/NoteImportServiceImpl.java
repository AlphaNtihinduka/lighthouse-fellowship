package com.lighthousefellowship.backend.service.impl;

import com.lighthousefellowship.backend.dto.response.NoteImportResponseDTO;
import com.lighthousefellowship.backend.exception.NoteImportFailedException;
import com.lighthousefellowship.backend.exception.NoteImportValidationException;
import com.lighthousefellowship.backend.exception.SermonNoteContentValidationException;
import com.lighthousefellowship.backend.model.NoteBlock;
import com.lighthousefellowship.backend.model.NoteSegment;
import com.lighthousefellowship.backend.model.enums.BlockType;
import com.lighthousefellowship.backend.model.enums.TextAlign;
import com.lighthousefellowship.backend.service.NoteImportService;
import com.lighthousefellowship.backend.service.PaperNoteReader;
import com.lighthousefellowship.backend.service.support.NoteContentValidator;
import com.lighthousefellowship.backend.service.support.PaperNote;
import com.lighthousefellowship.backend.service.support.PaperPage;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.security.SecureRandom;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Import from paper: checks the uploaded pages, has PaperNoteReader read them, and turns
 * the result into a draft that passes NoteContentValidator. Nothing is saved; the admin
 * reviews the draft in the editor (handwriting can be misread) and saves it as usual.
 *
 * Whatever the reader returns is treated as untrusted input: ids are generated here, a
 * blank answer longer than 3 words becomes plain text, and empty blocks are dropped,
 * each with a warning for the admin.
 */
@Service
@AllArgsConstructor
@Slf4j
public class NoteImportServiceImpl implements NoteImportService {

    static final int MAX_FILES = 4;
    // The Claude API limit for one image. The dashboard shrinks photos well below it.
    static final int MAX_IMAGE_BYTES = 5 * 1024 * 1024;
    static final String UNREADABLE_ANSWER = "?";

    private static final int MAX_TITLE_LENGTH = 200;
    private static final int MAX_PREACHER_LENGTH = 120;
    private static final int MAX_ANSWER_WORDS = 3;
    private static final String ID_ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final PaperNoteReader paperNoteReader;
    private final NoteContentValidator noteContentValidator;

    @Override
    public NoteImportResponseDTO importFromPaper(List<MultipartFile> files) {
        List<PaperPage> pages = readValidatedPages(files);
        PaperNote paper = paperNoteReader.read(pages);
        if (paper == null) {
            throw new NoteImportFailedException("The reading service returned nothing. Try again.", null);
        }

        List<String> warnings = new ArrayList<>();
        Draft draft = new Draft();
        List<NoteBlock> blocks = new ArrayList<>();
        if (paper.blocks() != null) {
            for (PaperNote.Block block : paper.blocks()) {
                NoteBlock converted = toNoteBlock(block, draft, warnings);
                if (converted != null) {
                    blocks.add(converted);
                }
            }
        }
        if (draft.unreadableBlanks > 0) {
            warnings.add(draft.unreadableBlanks + (draft.unreadableBlanks == 1 ? " blank" : " blanks")
                    + " could not be read and " + (draft.unreadableBlanks == 1 ? "is" : "are")
                    + " marked \"?\". Fill in the answer before publishing.");
        }

        List<NoteBlock> validated;
        try {
            validated = noteContentValidator.validate(blocks);
        } catch (SermonNoteContentValidationException exception) {
            throw new NoteImportFailedException(
                    "The sheet was read, but it could not be turned into a valid note: " + exception.getMessage(),
                    exception);
        }
        if (validated.isEmpty()) {
            warnings.add("No content was found on the sheet. Check that the photos show the whole page.");
        }

        String title = trimToLength(paper.title(), MAX_TITLE_LENGTH);
        if (title.isEmpty()) {
            warnings.add("No title was found. Type it in before saving.");
        }
        LocalDate sermonDate = parseSunday(paper.sermonDate(), warnings);
        String preacherName = trimToLength(paper.preacherName(), MAX_PREACHER_LENGTH);

        log.info("Note import produced blocks={} blanks={} unreadableBlanks={} warnings={}",
                validated.size(), draft.blankIds.size(), draft.unreadableBlanks, warnings.size());
        return new NoteImportResponseDTO(title, sermonDate, preacherName.isEmpty() ? null : preacherName,
                validated, warnings);
    }

    private static List<PaperPage> readValidatedPages(List<MultipartFile> files) {
        List<MultipartFile> present = files == null ? List.of() : files.stream()
                .filter(file -> file != null && !file.isEmpty())
                .toList();
        if (present.isEmpty()) {
            throw new NoteImportValidationException("Choose a photo or PDF of the sermon sheet");
        }
        if (present.size() > MAX_FILES) {
            throw new NoteImportValidationException("Upload at most " + MAX_FILES + " files at a time");
        }

        List<PaperPage> pages = new ArrayList<>(present.size());
        for (MultipartFile file : present) {
            byte[] bytes;
            try {
                bytes = file.getBytes();
            } catch (IOException exception) {
                throw new NoteImportValidationException("A file could not be read. Try uploading it again.");
            }
            PaperPage.Kind kind = detectKind(bytes);
            if (kind == null) {
                throw new NoteImportValidationException("Each file must be a JPEG, PNG or WebP photo, or a PDF");
            }
            if (kind != PaperPage.Kind.PDF && bytes.length > MAX_IMAGE_BYTES) {
                throw new NoteImportValidationException("Each photo must be at most 5 MB");
            }
            pages.add(new PaperPage(bytes, kind));
        }
        return pages;
    }

    private static PaperPage.Kind detectKind(byte[] bytes) {
        if (startsWith(bytes, 0, 0xFF, 0xD8, 0xFF)) {
            return PaperPage.Kind.JPEG;
        }
        if (startsWith(bytes, 0, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) {
            return PaperPage.Kind.PNG;
        }
        if (startsWith(bytes, 0, 'R', 'I', 'F', 'F') && startsWith(bytes, 8, 'W', 'E', 'B', 'P')) {
            return PaperPage.Kind.WEBP;
        }
        if (startsWith(bytes, 0, '%', 'P', 'D', 'F', '-')) {
            return PaperPage.Kind.PDF;
        }
        return null;
    }

    private static boolean startsWith(byte[] bytes, int offset, int... expected) {
        if (bytes.length < offset + expected.length) {
            return false;
        }
        for (int index = 0; index < expected.length; index++) {
            if ((bytes[offset + index] & 0xFF) != expected[index]) {
                return false;
            }
        }
        return true;
    }

    private NoteBlock toNoteBlock(PaperNote.Block block, Draft draft, List<String> warnings) {
        if (block == null || block.type() == null) {
            return null;
        }
        String id = draft.newId("b", draft.blockIds);
        return switch (block.type()) {
            case HEADING -> {
                List<NoteSegment> line = joinLines(block.lines(), draft, warnings);
                yield line.isEmpty() ? null
                        : new NoteBlock(id, BlockType.HEADING, line, block.numbered(), null, null, null, null, null);
            }
            case PARAGRAPH -> {
                List<NoteSegment> line = joinLines(block.lines(), draft, warnings);
                TextAlign align = block.align() == null ? TextAlign.LEFT : block.align();
                yield line.isEmpty() ? null
                        : new NoteBlock(id, BlockType.PARAGRAPH, line, null, null, null, align, null, null);
            }
            case LIST -> {
                List<List<NoteSegment>> items = new ArrayList<>();
                if (block.lines() != null) {
                    for (List<PaperNote.Segment> line : block.lines()) {
                        List<NoteSegment> item = toSegments(line, draft, warnings);
                        if (!item.isEmpty()) {
                            items.add(item);
                        }
                    }
                }
                yield items.isEmpty() ? null
                        : new NoteBlock(id, BlockType.LIST, null, null, null, null, null, items, null);
            }
            case SCRIPTURE -> {
                String text = strip(block.text());
                if (text.isEmpty()) {
                    yield null;
                }
                String reference = strip(block.reference());
                if (reference.isEmpty()) {
                    reference = UNREADABLE_ANSWER;
                    warnings.add("A scripture passage has no reference (marked \"?\"). Add it before publishing.");
                }
                yield new NoteBlock(id, BlockType.SCRIPTURE, null, null, text, reference, null, null, null);
            }
            case REFLECTION -> {
                String prompt = strip(block.prompt());
                yield prompt.isEmpty() ? null
                        : new NoteBlock(id, BlockType.REFLECTION, null, null, null, null, null, null, prompt);
            }
        };
    }

    // HEADING and PARAGRAPH hold one line; if the reader split one, the parts are joined.
    private List<NoteSegment> joinLines(List<List<PaperNote.Segment>> lines, Draft draft, List<String> warnings) {
        List<NoteSegment> joined = new ArrayList<>();
        if (lines == null) {
            return joined;
        }
        for (List<PaperNote.Segment> line : lines) {
            List<NoteSegment> segments = toSegments(line, draft, warnings);
            if (segments.isEmpty()) {
                continue;
            }
            if (!joined.isEmpty()) {
                joined.add(new NoteSegment(" ", null, null));
            }
            joined.addAll(segments);
        }
        return joined;
    }

    private List<NoteSegment> toSegments(List<PaperNote.Segment> line, Draft draft, List<String> warnings) {
        List<NoteSegment> segments = new ArrayList<>();
        if (line == null) {
            return segments;
        }
        for (PaperNote.Segment segment : line) {
            if (segment == null || segment.text() == null) {
                continue;
            }
            if (!segment.blank()) {
                if (!segment.text().isEmpty()) {
                    segments.add(new NoteSegment(segment.text(), null, null));
                }
                continue;
            }

            String answer = segment.text().strip().replaceAll("\\s+", " ");
            if (answer.isEmpty() || answer.equals(UNREADABLE_ANSWER)) {
                draft.unreadableBlanks++;
                answer = UNREADABLE_ANSWER;
            } else if (answer.split(" ").length > MAX_ANSWER_WORDS) {
                // A blank's answer is 1 to 3 words (ADR 0002); a longer one was most likely
                // printed text read as handwriting, so it is kept as text.
                warnings.add("\"" + answer + "\" is longer than 3 words, so it was kept as text instead of a blank.");
                segments.add(new NoteSegment(answer, null, null));
                continue;
            }
            segments.add(new NoteSegment(null, draft.newId("k", draft.blankIds), answer));
        }
        boolean visible = segments.stream().anyMatch(s -> s.blankId() != null || !s.text().isBlank());
        return visible ? segments : new ArrayList<>();
    }

    private static LocalDate parseSunday(String value, List<String> warnings) {
        String text = strip(value);
        if (text.isEmpty()) {
            warnings.add("No sermon date was found. Pick the Sunday before saving.");
            return null;
        }
        try {
            LocalDate date = LocalDate.parse(text);
            if (date.getDayOfWeek() != DayOfWeek.SUNDAY) {
                warnings.add("The date on the sheet (" + date + ") is not a Sunday. Pick the right Sunday before saving.");
                return null;
            }
            return date;
        } catch (DateTimeParseException exception) {
            warnings.add("The sermon date could not be read. Pick the Sunday before saving.");
            return null;
        }
    }

    private static String strip(String value) {
        return value == null ? "" : value.strip();
    }

    private static String trimToLength(String value, int maxLength) {
        String stripped = strip(value);
        return stripped.length() > maxLength ? stripped.substring(0, maxLength).strip() : stripped;
    }

    // Ids in the same format the dashboard generates (noteDraft.ts newId).
    private static final class Draft {
        private final Set<String> blockIds = new HashSet<>();
        private final Set<String> blankIds = new HashSet<>();
        private int unreadableBlanks;

        private String newId(String prefix, Set<String> taken) {
            while (true) {
                StringBuilder id = new StringBuilder(prefix).append('-');
                for (int index = 0; index < 10; index++) {
                    id.append(ID_ALPHABET.charAt(RANDOM.nextInt(ID_ALPHABET.length())));
                }
                if (taken.add(id.toString())) {
                    return id.toString();
                }
            }
        }
    }
}
