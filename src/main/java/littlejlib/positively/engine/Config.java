package littlejlib.positively.engine;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import lombok.Data;
import lombok.experimental.Accessors;

import static littlejlib.positively.engine.Patterns.*;

/** The active configuration: the built-ins, overlaid with a project's .positively.toml by {@link ConfigLoader}. */
@Data
@Accessors(fluent = true)
public final class Config {
    Path root;
    Path configPath;
    List<Phrase> phraseMap = PHRASE_MAP;
    Map<String, String> wordMap = WORD_MAP;
    List<Rule> blockerPatterns = BLOCKER_PATTERNS;
    List<Rule> cautionPatterns = CAUTION_PATTERNS;
    Set<String> identifierExclusions = IDENTIFIER_EXCLUSIONS;
    Set<String> stringExclusions = STRING_EXCLUSIONS;
    Set<String> technicalTerms = TECHNICAL_TERMS;
    Set<String> skipParts = SKIP_PARTS;
    Set<String> proseExts = PROSE_EXTS;
    Set<String> sourceExts = SOURCE_EXTS;
    List<String> warnings = new ArrayList<>();

    private Object $phrasesFor, $wordsFor;
    private List<Phrase> $phrases, $words;

    public static Config at(Path root) {
        return new Config().root(root);
    }

    public Set<String> secretTerms() {
        return SECRET_TERMS;
    }

    public List<Phrase> compiledPhrases() {
        if ($phrasesFor != phraseMap) {
            $phrases = buildPhrasePatterns(phraseMap);
            $phrasesFor = phraseMap;
        }
        return $phrases;
    }

    public List<Phrase> compiledWords() {
        if ($wordsFor != wordMap) {
            $words = buildWordPatterns(wordMap);
            $wordsFor = wordMap;
        }
        return $words;
    }
}
