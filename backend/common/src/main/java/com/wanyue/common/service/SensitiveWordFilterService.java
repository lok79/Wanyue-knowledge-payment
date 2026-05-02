package com.wanyue.common.service;

import jakarta.annotation.PostConstruct;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class SensitiveWordFilterService {
    private static final String WORD_LIST_PATTERN = "classpath*:content-security/*.txt";

    private final ContentSecurityProperties properties;
    private volatile TrieNode root = new TrieNode();

    public SensitiveWordFilterService(ContentSecurityProperties properties) {
        this.properties = properties;
    }

    @PostConstruct
    public void init() {
        rebuildTrie();
    }

    public boolean containsSensitiveWord(String text) {
        return findFirstMatch(text) != null;
    }

    public String findFirstMatch(String text) {
        List<Character> normalizedChars = normalizeToCharList(text);
        for (int start = 0; start < normalizedChars.size(); start++) {
            TrieNode node = root;
            for (int index = start; index < normalizedChars.size(); index++) {
                node = node.children.get(normalizedChars.get(index));
                if (node == null) {
                    break;
                }
                if (node.terminal) {
                    return node.word;
                }
            }
        }
        return null;
    }

    private void rebuildTrie() {
        TrieNode newRoot = new TrieNode();
        LinkedHashSet<String> normalizedWords = new LinkedHashSet<>();
        for (String word : loadSensitiveWords()) {
            String normalized = normalize(word);
            if (!normalized.isBlank()) {
                normalizedWords.add(normalized);
            }
        }
        for (String word : normalizedWords) {
            TrieNode current = newRoot;
            for (int index = 0; index < word.length(); index++) {
                char currentChar = word.charAt(index);
                current = current.children.computeIfAbsent(currentChar, key -> new TrieNode());
            }
            current.terminal = true;
            current.word = word;
        }
        root = newRoot;
    }

    private List<String> loadSensitiveWords() {
        try {
            Resource[] resources = new PathMatchingResourcePatternResolver().getResources(WORD_LIST_PATTERN);
            if (resources.length == 0) {
                throw new IllegalStateException("No sensitive word files found for pattern: " + WORD_LIST_PATTERN);
            }
            List<Resource> sortedResources = new ArrayList<>(List.of(resources));
            sortedResources.sort(Comparator.comparing(resource -> {
                try {
                    return resource.getURL().toString();
                } catch (IOException ex) {
                    return resource.getDescription();
                }
            }));

            List<String> words = new ArrayList<>();
            for (Resource resource : sortedResources) {
                words.addAll(readWords(resource));
            }
            return words;
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to read sensitive word files for pattern: " + WORD_LIST_PATTERN, ex);
        }
    }

    private List<String> readWords(Resource resource) throws IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
            return reader.lines()
                    .map(String::trim)
                    .filter(line -> !line.isEmpty())
                    .filter(line -> !line.startsWith("#"))
                    .toList();
        }
    }

    private List<Character> normalizeToCharList(String text) {
        return normalize(text).chars()
                .mapToObj(value -> (char) value)
                .toList();
    }

    private String normalize(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        StringBuilder builder = new StringBuilder(text.length());
        for (int index = 0; index < text.length(); index++) {
            char normalizedChar = normalizeChar(text.charAt(index));
            if (shouldSkip(normalizedChar)) {
                continue;
            }
            builder.append(normalizedChar);
        }
        return builder.toString();
    }

    private char normalizeChar(char value) {
        char normalized = value;
        if (properties.isNormalizeFullWidth()) {
            if (normalized == '\u3000') {
                normalized = ' ';
            } else if (normalized >= '\uFF01' && normalized <= '\uFF5E') {
                normalized = (char) (normalized - 65248);
            }
        }
        if (properties.isIgnoreCase()) {
            normalized = Character.toLowerCase(normalized);
        }
        return normalized;
    }

    private boolean shouldSkip(char value) {
        if (!properties.isSkipSeparators()) {
            return false;
        }
        if (Character.isWhitespace(value)) {
            return true;
        }
        return switch (Character.getType(value)) {
            case Character.CONNECTOR_PUNCTUATION,
                 Character.DASH_PUNCTUATION,
                 Character.START_PUNCTUATION,
                 Character.END_PUNCTUATION,
                 Character.INITIAL_QUOTE_PUNCTUATION,
                 Character.FINAL_QUOTE_PUNCTUATION,
                 Character.OTHER_PUNCTUATION,
                 Character.MATH_SYMBOL,
                 Character.CURRENCY_SYMBOL,
                 Character.MODIFIER_SYMBOL,
                 Character.OTHER_SYMBOL,
                 Character.SPACE_SEPARATOR,
                 Character.LINE_SEPARATOR,
                 Character.PARAGRAPH_SEPARATOR -> true;
            default -> false;
        };
    }

    private static final class TrieNode {
        private final Map<Character, TrieNode> children = new ConcurrentHashMap<>();
        private boolean terminal;
        private String word;
    }
}
