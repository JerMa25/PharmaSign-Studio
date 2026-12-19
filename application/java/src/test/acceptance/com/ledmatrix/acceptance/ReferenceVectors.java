package com.ledmatrix.acceptance;

import com.ledmatrix.domain.CellState;
import com.ledmatrix.domain.MatrixConfiguration;
import com.ledmatrix.domain.Pattern;
import com.ledmatrix.domain.PatternOrigin;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Les motifs de référence de CA-03 (resources/reference/binary-vectors.json) : 12 du prototype
 * + les 2 vecteurs du SDD § 5.2.2.2 B. Les octets attendus ont été écrits À L'AVANCE (risque R-09) :
 * ils ne sont jamais recalculés par le code testé.
 */
record ReferenceVectors(String name, String source, int rows, int columns, List<String> cells, byte[] expected) {

    static List<ReferenceVectors> load() {
        try (InputStream in = ReferenceVectors.class.getClassLoader().getResourceAsStream("reference/binary-vectors.json")) {
            JsonNode root = JsonMapper.builder().build().readTree(in);
            List<ReferenceVectors> result = new ArrayList<>();
            for (JsonNode v : root.get("vectors")) {
                List<String> cells = new ArrayList<>();
                v.get("cells").forEach(c -> cells.add(c.asString()));
                result.add(new ReferenceVectors(v.get("name").asString(), v.get("source").asString(),
                        v.get("rows").asInt(), v.get("columns").asInt(), List.copyOf(cells),
                        HexFormat.of().parseHex(v.get("expectedHex").asString().replace(" ", ""))));
            }
            return result;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    Pattern toPattern() {
        Pattern p = new Pattern(UUID.randomUUID(), name, PatternOrigin.GRAPHICAL, new MatrixConfiguration(rows, columns), null);
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < columns; c++) {
                if (cells.get(r).charAt(c) == '1') {
                    p.setCellState(r, c, CellState.ON);
                }
            }
        }
        return p;
    }

    @Override
    public String toString() {
        return name + " (" + rows + " x " + columns + ")";
    }
}
