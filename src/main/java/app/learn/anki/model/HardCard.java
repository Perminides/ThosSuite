package app.learn.anki.model;

/** Eine Karte und wie oft sie im betrachteten Zeitraum falsch war. */
public record HardCard(Card card, int mistakes) {}
