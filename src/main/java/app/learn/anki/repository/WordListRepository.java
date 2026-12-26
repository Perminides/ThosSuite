package app.learn.anki.repository;

import app.learn.anki.model.WordLists;

/**
 * Die Tür zu den Wortlisten der Decks. Singleton, weil es genau einen Satz Listen gibt, der sich zur
 * Laufzeit nicht ändert: Gelesen wird einmal, beim ersten Zugriff.
 */
public class WordListRepository {
	private static WordListRepository instance;

	private final WordLists wordLists;

	private WordListRepository() {
		wordLists = new CsvWordListSource().loadAll();
	}

	public static WordListRepository getInstance() {
		if (instance == null) {
			instance = new WordListRepository();
		}
		return instance;
	}

	public WordLists getWordLists() {
		return wordLists;
	}
}
