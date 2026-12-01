package com.lighthousefellowship.backend.repository;

import com.lighthousefellowship.backend.model.SermonNoteCover;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface SermonNoteCoverRepository extends JpaRepository<SermonNoteCover, UUID> {
}
