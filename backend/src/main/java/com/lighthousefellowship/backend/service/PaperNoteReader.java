package com.lighthousefellowship.backend.service;

import com.lighthousefellowship.backend.service.support.PaperNote;
import com.lighthousefellowship.backend.service.support.PaperPage;

import java.util.List;

// Reads a photographed or scanned sermon sheet, including handwritten answers.
// Implemented with Claude (ClaudePaperNoteReader); mocked in tests.
public interface PaperNoteReader {

    PaperNote read(List<PaperPage> pages);
}
