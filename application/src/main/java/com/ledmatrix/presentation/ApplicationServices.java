package com.ledmatrix.presentation;

import com.ledmatrix.application.usecase.BrowsePatternLibraryUseCase;
import com.ledmatrix.application.usecase.ConfigureMatrixUseCase;
import com.ledmatrix.application.usecase.ConvertTextToPatternUseCase;
import com.ledmatrix.application.usecase.CreateOrEditPatternUseCase;
import com.ledmatrix.application.usecase.ExportBinaryUseCase;
import com.ledmatrix.application.usecase.GenerateBinaryUseCase;
import com.ledmatrix.application.usecase.LoadPatternUseCase;
import com.ledmatrix.application.usecase.OpenProjectUseCase;
import com.ledmatrix.application.usecase.RecentProjectsUseCase;
import com.ledmatrix.application.usecase.SaveProjectUseCase;
import com.ledmatrix.application.validation.DimensionValidator;
import com.ledmatrix.application.validation.MatrixLimits;

/**
 * Tout ce que l'interface a le droit d'appeler : les 9 cas d'utilisation du SDD (F-2), les projets
 * récents (UXD D-19, proposition) et la validation C12. L'interface ne connaît ni le moteur, ni les fichiers, ni les adaptateurs :
 * la classe de démarrage (com.ledmatrix.Launcher) construit cet objet et le lui donne.
 */
public record ApplicationServices(
        ConfigureMatrixUseCase configureMatrix,
        CreateOrEditPatternUseCase editPattern,
        GenerateBinaryUseCase generateBinary,
        SaveProjectUseCase saveProject,
        OpenProjectUseCase openProject,
        ExportBinaryUseCase exportBinary,
        ConvertTextToPatternUseCase convertText,
        BrowsePatternLibraryUseCase browseLibrary,
        LoadPatternUseCase loadPattern,
        RecentProjectsUseCase recentProjects,
        DimensionValidator dimensionValidator,
        MatrixLimits limits) {
}
