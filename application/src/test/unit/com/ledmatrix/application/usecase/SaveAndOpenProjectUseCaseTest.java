package com.ledmatrix.application.usecase;

import com.ledmatrix.application.port.ProjectRepositoryPort;
import com.ledmatrix.application.validation.ErrorCode;
import com.ledmatrix.application.validation.OperationError;
import com.ledmatrix.application.validation.OperationException;
import com.ledmatrix.domain.Project;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** TC-40 : SaveProjectUseCase et OpenProjectUseCase avec un FAUX dépôt en mémoire (aucun accès disque). */
class SaveAndOpenProjectUseCaseTest {

    /** Faux port : un simple dictionnaire chemin → projet. */
    private static final class InMemoryRepository implements ProjectRepositoryPort {
        final Map<Path, Project> files = new HashMap<>();

        @Override
        public void save(Project project, Path destination) {
            files.put(destination, project);
        }

        @Override
        public Project load(Path source) {
            Project p = files.get(source);
            if (p == null) {
                throw new OperationException(OperationError.of(ErrorCode.FILE_NOT_FOUND, "name", source.getFileName().toString()));
            }
            return p;
        }
    }

    private static final Path FILE = Path.of("projets", "croix.ledproj");
    private final InMemoryRepository repository = new InMemoryRepository();

    @Test
    @DisplayName("TC-40 : enregistrer confie le projet au port, à la destination choisie")
    void enregistrer() {
        Project project = Fixtures.project("Croix");
        new SaveProjectUseCase(repository).execute(project, FILE);
        assertSame(project, repository.files.get(FILE));
    }

    @Test
    @DisplayName("TC-40 : ouvrir renvoie le projet lu par le port")
    void ouvrir() {
        Project project = Fixtures.project("Croix");
        repository.files.put(FILE, project);
        assertSame(project, new OpenProjectUseCase(repository).execute(FILE));
    }

    @Test
    @DisplayName("TC-21 : l'erreur du port (fichier introuvable) remonte telle quelle")
    void ouvrirFichierAbsent() {
        OperationException e = assertThrows(OperationException.class,
                () -> new OpenProjectUseCase(repository).execute(Path.of("absent.ledproj")));
        assertEquals(ErrorCode.FILE_NOT_FOUND, e.code());
    }

    @Test
    @DisplayName("Un projet invalide (nom vide) n'est pas enregistré → INVALID_PROJECT")
    void projetInvalideRefuse() {
        OperationException e = assertThrows(OperationException.class,
                () -> new SaveProjectUseCase(repository).execute(Fixtures.project("   "), FILE));
        assertEquals(ErrorCode.INVALID_PROJECT, e.code());
        assertTrue(repository.files.isEmpty());
    }

    @Test
    @DisplayName("Paramètres absents : NullPointerException, rien n'est enregistré")
    void parametresNull() {
        SaveProjectUseCase save = new SaveProjectUseCase(repository);
        assertThrows(NullPointerException.class, () -> save.execute(null, FILE));
        assertThrows(NullPointerException.class, () -> save.execute(Fixtures.project("Croix"), null));
        assertThrows(NullPointerException.class, () -> new OpenProjectUseCase(repository).execute(null));
        assertTrue(repository.files.isEmpty());
    }
}
