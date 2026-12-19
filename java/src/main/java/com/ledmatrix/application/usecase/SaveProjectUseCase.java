package com.ledmatrix.application.usecase;

import com.ledmatrix.application.port.ProjectRepositoryPort;
import com.ledmatrix.application.validation.ErrorCode;
import com.ledmatrix.application.validation.OperationError;
import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.domain.Project;
import java.nio.file.Path;
import java.util.Objects;

/**
 * OS-05, sauvegarde (SDD). Signature F-2 : execute(project, destination) : void.
 * Dépend du PORT ProjectRepositoryPort, jamais de JsonProjectRepository (règle de F-2).
 */
public final class SaveProjectUseCase {

    private final ProjectRepositoryPort repository;

    public SaveProjectUseCase(ProjectRepositoryPort repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    public void execute(Project project, Path destination) {
        Objects.requireNonNull(project, "project");
        Objects.requireNonNull(destination, "destination");
        if (!project.isValid()) {
            throw new OperationException(OperationError.of(ErrorCode.INVALID_PROJECT));
        }
        repository.save(project, destination);
    }
}
