package com.ledmatrix.presentation;

import com.ledmatrix.domain.HardwareClock;
import com.ledmatrix.domain.HardwareProfile;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory.IntegerSpinnerValueFactory;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

/**
 * Horloge du montage (UXD D-23) : fréquence de l'oscillateur et diviseur entre le compteur de balayage
 * et le compteur d'images. Sert à afficher des durées justes sur la vraie carte (horloge mesurée) ou
 * sur un autre schéma (autre diviseur). Les octets exportés ne changent pas.
 */
final class ClockDialog extends Dialog<ClockDialog.Choice> {

    /** Réglage choisi : revenir au schéma, ou appliquer un réglage (horloge connue ou inconnue). */
    record Choice(boolean schematic, ClockSetting setting) {
    }

    private static final Pattern FREQUENCY = Pattern.compile(
            "([0-9][0-9   ]*(?:[.,][0-9]+)?)[\\s\u00A0\u202F]*(k|K|M)?[\\s\u00A0\u202F]*(?:hz|Hz|HZ)?");

    private final TextField frequency = new TextField();
    private final Spinner<Integer> divider = new Spinner<>(new IntegerSpinnerValueFactory(1, HardwareClock.MAX_DIVIDER, 1));
    private final Label result = new Label();
    private final HardwareProfile profile;

    ClockDialog(HardwareProfile profile, Optional<HardwareClock> schematic) {
        this.profile = profile;
        setTitle(Texts.get("clock.title"));
        setHeaderText(Texts.get("clock.header", "montage", HardwareTexts.label(profile)));
        ButtonType apply = new ButtonType(Texts.get("clock.apply"), ButtonBar.ButtonData.OK_DONE);
        ButtonType reset = new ButtonType(Texts.get("clock.schematic"), ButtonBar.ButtonData.LEFT);
        getDialogPane().getButtonTypes().addAll(reset, Dialogs.CANCEL, apply);
        Help.tip((javafx.scene.control.Button) getDialogPane().lookupButton(reset),
                schematic.map(c -> Texts.get("clock.schematic.tip", "frequency", hertz(c.frequencyHz()), "divider", c.divider()))
                        .orElse(Texts.get("clock.schematic.unknown")));

        profile.knownClock().ifPresent(c -> {
            frequency.setText(plain(c.frequencyHz()));
            divider.getValueFactory().setValue(c.divider());
        });
        frequency.setPromptText(Texts.get("clock.frequency.prompt"));
        frequency.setPrefColumnCount(10);
        frequency.setAccessibleText(Texts.get("clock.frequency"));
        divider.setEditable(true);
        divider.setPrefWidth(110);
        divider.setAccessibleText(Texts.get("clock.divider"));
        Label frequencyLabel = new Label(Texts.get("clock.frequency"));
        frequencyLabel.setLabelFor(frequency);
        Label dividerLabel = new Label(Texts.get("clock.divider"));
        dividerLabel.setLabelFor(divider);

        GridPane fields = new GridPane(8, 8);
        fields.addRow(0, Help.titled(frequencyLabel, Help.bubble(Texts.get("clock.frequency.help"))), frequency);
        fields.addRow(1, Help.titled(dividerLabel, Help.bubble(Texts.get("clock.divider.help",
                "addresses", profile.bytesPerImage()))), divider);
        result.setWrapText(true);
        result.setMinHeight(Label.USE_PREF_SIZE);
        result.setMaxWidth(460);
        VBox content = new VBox(12, fields, result);
        getDialogPane().setContent(content);

        frequency.textProperty().addListener((o, a, b) -> update(apply));
        divider.valueProperty().addListener((o, a, b) -> update(apply));
        update(apply);

        setResultConverter(type -> {
            if (type == reset) {
                return new Choice(true, null);
            }
            if (type == apply) {
                OptionalDouble f = parse(frequency.getText());
                return new Choice(false, f.isPresent()
                        ? new ClockSetting(new HardwareClock(f.getAsDouble(), divider.getValue())) : ClockSetting.UNKNOWN);
            }
            return null;
        });
    }

    /** Durée d'une image, ou message d'erreur ; « Appliquer » n'est actif que si la saisie est valide. */
    private void update(ButtonType apply) {
        boolean valid = true;
        if (frequency.getText().isBlank()) {
            result.setText(Texts.get("clock.result.unknown"));
            result.getStyleClass().setAll("label", "secondaire");
        } else {
            OptionalDouble f = parse(frequency.getText());
            Integer d = divider.getValue();
            if (f.isEmpty() || d == null) {
                valid = false;
                result.setText(Texts.get("clock.result.invalid"));
                result.getStyleClass().setAll("label", "message-erreur");
            } else {
                HardwareClock clock = new HardwareClock(f.getAsDouble(), d);
                result.setText(Texts.get("clock.result", "image", HardwareTexts.duration(clock.imagePeriod(profile.bytesPerImage())),
                        "addresses", profile.bytesPerImage(), "divider", d, "frequency", hertz(f.getAsDouble())));
                result.getStyleClass().setAll("label");
            }
        }
        getDialogPane().lookupButton(apply).setDisable(!valid);
        Dialogs.fit(this);
    }

    /**
     * « 2500 », « 2 500 », « 2,5 kHz », « 1 MHz » : nombre de hertz, ou vide si la saisie n'en est pas
     * un ou sort des bornes de {@link HardwareClock}.
     */
    static OptionalDouble parse(String text) {
        if (text == null) {
            return OptionalDouble.empty();
        }
        Matcher m = FREQUENCY.matcher(text.strip());
        if (!m.matches()) {
            return OptionalDouble.empty();
        }
        double value;
        try {
            value = Double.parseDouble(m.group(1).replaceAll("[   ]", "").replace(',', '.'));
        } catch (NumberFormatException e) {
            return OptionalDouble.empty();
        }
        if (m.group(2) != null) {
            value *= m.group(2).equalsIgnoreCase("k") ? 1e3 : 1e6;
        }
        return value > 0 && value <= HardwareClock.MAX_FREQUENCY_HZ ? OptionalDouble.of(value) : OptionalDouble.empty();
    }

    /** 2500.0 → « 2 500 Hz » ; 2500.5 → « 2 500,5 Hz ». */
    static String hertz(double value) {
        return plain(value) + " Hz";
    }

    private static String plain(double value) {
        if (value == Math.rint(value) && value < Long.MAX_VALUE) {
            return HardwareTexts.thousands((long) value);
        }
        String s = String.format(Locale.FRANCE, "%,.3f", value).replaceAll("0+$", "").replaceAll(",$", "");
        return s.replace(' ', ' ');
    }
}
