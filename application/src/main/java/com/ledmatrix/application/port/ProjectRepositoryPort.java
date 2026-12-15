package com.ledmatrix.application.port;

import com.ledmatrix.domain.Project;
import java.nio.file.Path;

/**
 * Port de persistance des projets (SDD F-2). Implémenté par JsonProjectRepository.
 * En cas d'échec, lève une OperationException (C12) : FILE_NOT_FOUND, PROJECT_UNREADABLE,
 * UNSUPPORTED_SCHEMA_VERSION, WRITE_FAILED, WRITE_INTERRUPTED ou DISK_FULL.
 */
public interface ProjectRepositoryPort {
    void save(Project project, Path destination);

    Project load(Path source);
}
