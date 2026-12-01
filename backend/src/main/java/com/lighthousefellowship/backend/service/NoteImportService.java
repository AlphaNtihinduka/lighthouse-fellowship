package com.lighthousefellowship.backend.service;

import com.lighthousefellowship.backend.dto.response.NoteImportResponseDTO;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface NoteImportService {

    // Reads the pages into a draft. Nothing is saved: the admin reviews it in the
    // editor and saves it like a note typed by hand.
    NoteImportResponseDTO importFromPaper(List<MultipartFile> files);
}
