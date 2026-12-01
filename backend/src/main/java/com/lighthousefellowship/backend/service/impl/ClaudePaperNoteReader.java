package com.lighthousefellowship.backend.service.impl;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.errors.AnthropicException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.errors.PermissionDeniedException;
import com.anthropic.errors.RateLimitException;
import com.anthropic.errors.UnauthorizedException;
import com.anthropic.models.messages.Base64ImageSource;
import com.anthropic.models.messages.Base64PdfSource;
import com.anthropic.models.messages.ContentBlockParam;
import com.anthropic.models.messages.DocumentBlockParam;
import com.anthropic.models.messages.ImageBlockParam;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.StructuredMessage;
import com.anthropic.models.messages.StructuredMessageCreateParams;
import com.anthropic.models.messages.StructuredOutputConfig;
import com.anthropic.models.messages.TextBlockParam;
import com.lighthousefellowship.backend.exception.NoteImportFailedException;
import com.lighthousefellowship.backend.exception.NoteImportUnavailableException;
import com.lighthousefellowship.backend.service.PaperNoteReader;
import com.lighthousefellowship.backend.service.support.PaperNote;
import com.lighthousefellowship.backend.service.support.PaperPage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * Reads a sermon sheet with Claude: the photos or PDF go to the Messages API with a
 * structured-output schema (PaperNote), so the answer is always parseable JSON. The
 * API key stays on the server (secrets-and-config-management); without one the import
 * is simply unavailable and everything else keeps working.
 *
 * Sermon sheets hold no visitor data, so nothing personal is sent. The page content is
 * never logged, only token usage.
 */
@Service
@Slf4j
public class ClaudePaperNoteReader implements PaperNoteReader {

    // Reading handwriting on a long sheet can take a minute or two at high effort.
    private static final Duration TIMEOUT = Duration.ofMinutes(4);
    private static final long MAX_TOKENS = 16_000L;

    static final String SYSTEM_PROMPT = """
            You transcribe printed church sermon note sheets that someone has filled in by hand.
            The sheet is given as one or more photos or a PDF (usually a front and a back page).

            Return the whole sheet in the given JSON format:
            - title, preacherName and sermonDate come from the sheet's header and footer. Do not
              repeat the header ("Sermon Notes", the title, the logo) or the footer (preacher,
              church name, date, "(over)", "(con't)") as blocks.
            - blocks follow the reading order: front page top to bottom, then the back page.
            - HEADING: a main point or section title, as one line. Main points numbered I, II, III
              get numbered=true and the numeral left out of the text.
            - SCRIPTURE: a quoted Bible passage, with its reference (e.g. "1 Samuel 17:40-47").
              If a passage continues onto the next page, return it as one block.
            - PARAGRAPH: ordinary text, as one line (join the printed line breaks with spaces).
              align=CENTER only for a visibly centred line.
            - LIST: a numbered list, one line per item, without the numbers.
            - REFLECTION: a question or prompt followed by empty space for the reader's own
              thoughts. Do not transcribe what the reader wrote in that space.

            Fill-in blanks: a printed underline (or gap) where the reader wrote a word. Make it a
            segment with blank=true whose text is the handwritten answer, 1 to 3 words. Keep the
            printed text around it as separate segments, including the spaces next to the blank,
            e.g. [{"text": "God is ", "blank": false}, {"text": "faithful", "blank": true},
            {"text": " to us.", "blank": false}].
            If a blank was left empty or the handwriting cannot be read, still return the blank
            with the text "?". Never guess a word that is not written there.

            Ignore anything else handwritten (doodles, personal notes in the margins).
            Copy the printed text exactly, including its punctuation and capitals.
            Unused fields: empty string, empty list or false.
            """;

    private final AnthropicClient client;
    private final String model;

    public ClaudePaperNoteReader(
            @Value("${app.note-import.anthropic-api-key:}") String apiKey,
            @Value("${app.note-import.model}") String model
    ) {
        this.client = apiKey == null || apiKey.isBlank()
                ? null
                : AnthropicOkHttpClient.builder().apiKey(apiKey).timeout(TIMEOUT).maxRetries(2).build();
        this.model = model;
    }

    @Override
    public PaperNote read(List<PaperPage> pages) {
        if (client == null) {
            throw new NoteImportUnavailableException(
                    "Import from paper is not set up on this server (ANTHROPIC_API_KEY is missing)");
        }

        StructuredMessageCreateParams<PaperNote> params = buildParams(pages);

        StructuredMessage<PaperNote> message;
        try {
            message = client.messages().create(params);
        } catch (UnauthorizedException | PermissionDeniedException exception) {
            log.error("Claude rejected the API key for note import: {}", exception.getMessage());
            throw new NoteImportUnavailableException(
                    "Import from paper is not working: the server's Anthropic API key was rejected");
        } catch (RateLimitException exception) {
            throw new NoteImportFailedException(
                    "The reading service is busy right now. Try again in a minute.", exception);
        } catch (AnthropicServiceException exception) {
            throw new NoteImportFailedException(
                    "The reading service returned an error (" + exception.statusCode() + "). Try again later.",
                    exception);
        } catch (AnthropicException exception) {
            throw new NoteImportFailedException("The reading service could not be reached. Try again later.",
                    exception);
        }

        log.info("Note import read pages={} model={} inputTokens={} outputTokens={} stopReason={}",
                pages.size(), model, message.usage().inputTokens(), message.usage().outputTokens(),
                message.stopReason().map(Object::toString).orElse("none"));

        StopReason stopReason = message.stopReason().orElse(null);
        if (StopReason.REFUSAL.equals(stopReason)) {
            throw new NoteImportFailedException("The reading service declined to read these pages.", null);
        }
        if (StopReason.MAX_TOKENS.equals(stopReason)) {
            throw new NoteImportFailedException(
                    "The sheet is too long to read in one go. Try importing fewer pages.", null);
        }
        try {
            return message.content().stream()
                    .flatMap(block -> block.text().stream())
                    .map(textBlock -> textBlock.text())
                    .findFirst()
                    .orElseThrow(() -> new NoteImportFailedException("The reading service returned no text.", null));
        } catch (AnthropicException exception) {
            throw new NoteImportFailedException("The reading service returned an unreadable answer. Try again.",
                    exception);
        }
    }

    // Package-private so a test can check, without calling the API, that the request
    // and the PaperNote schema build (the SDK validates the schema locally).
    StructuredMessageCreateParams<PaperNote> buildParams(List<PaperPage> pages) {
        List<ContentBlockParam> content = new ArrayList<>(pages.size() + 1);
        for (PaperPage page : pages) {
            content.add(toContentBlock(page));
        }
        content.add(ContentBlockParam.ofText(TextBlockParam.builder()
                .text("Transcribe this sermon note sheet, including the handwritten answers in the blanks.")
                .build()));

        return MessageCreateParams.builder()
                .model(model)
                .maxTokens(MAX_TOKENS)
                .system(SYSTEM_PROMPT)
                .outputConfig(StructuredOutputConfig.<PaperNote>builder()
                        .format(PaperNote.class)
                        // Handwriting is the hard part; high effort reads it more carefully.
                        .effort(OutputConfig.Effort.HIGH)
                        .build())
                .addUserMessageOfContentBlockParams(content)
                .build();
    }

    private static ContentBlockParam toContentBlock(PaperPage page) {
        String data = Base64.getEncoder().encodeToString(page.bytes());
        if (page.kind() == PaperPage.Kind.PDF) {
            return ContentBlockParam.ofDocument(DocumentBlockParam.builder()
                    .source(Base64PdfSource.builder().data(data).build())
                    .build());
        }
        Base64ImageSource.MediaType mediaType = switch (page.kind()) {
            case JPEG -> Base64ImageSource.MediaType.IMAGE_JPEG;
            case PNG -> Base64ImageSource.MediaType.IMAGE_PNG;
            case WEBP -> Base64ImageSource.MediaType.IMAGE_WEBP;
            case PDF -> throw new IllegalStateException("handled above");
        };
        return ContentBlockParam.ofImage(ImageBlockParam.builder()
                .source(Base64ImageSource.builder().data(data).mediaType(mediaType).build())
                .build());
    }
}
