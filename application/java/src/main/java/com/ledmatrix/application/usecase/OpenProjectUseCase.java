package com.ledmatrix.application.usecase;

import com.ledmatrix.application.port.ProjectRepositoryPort;
import com.ledmatrix.domain.Project;
import java.nio.file.Path;
import java.util.Objects;

/**
 * OS-05, ouverture (SDD). Signature F-2 : execute(source) : Project.
 * Les contrôles du fichier (format, version, invariants) sont faits par l'adaptateur ;
 * ses erreurs (OperationException) remontent telles quelles à l'interface.
 */
public final class OpenProjectUseCase {

    private final ProjectRepositoryPort repository;

    public OpenProjectUseCase(ProjectRepositoryPort repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    public Project execute(Path source) {
        Objects.requireNonNull(source, "source");
        return repository.load(source);
    }
}
