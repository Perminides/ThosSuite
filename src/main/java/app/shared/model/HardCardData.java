package app.shared.model;

import java.time.LocalDate;

/** Was die Liste der schwersten Karten zu einer Karte zeigt. */
public record HardCardData(String text, int mistakes, int level, LocalDate lastPlayed) {}
