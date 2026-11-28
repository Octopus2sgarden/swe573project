package org.indigenouscrafts.platform.craft.dto;

import java.time.Instant;
import java.util.List;

import org.indigenouscrafts.platform.craft.Craft;
import org.indigenouscrafts.platform.ontology.OntologyTerm.Vocabulary;

/** One card in the craft list (#33): just enough to show a card, not the whole craft. */
public record CraftSummary(
        Long id,
        String name,
        String localName,
        String excerpt,
        List<String> categories,
        String author,
        Instant createdAt,
        String coverImageUrl) {

    private static final int EXCERPT_LENGTH = 200;

    /** coverImageUrl is null when the craft has no photo yet. */
    public static CraftSummary from(Craft craft, String coverImageUrl) {
        List<String> categories = craft.getTerms().stream()
                .filter(t -> t.getTerm().getVocabulary() == Vocabulary.CATEGORY)
                .map(t -> t.getTerm().getLabel())
                .toList();
        return new CraftSummary(
                craft.getId(),
                craft.getName(),
                craft.getLocalName(),
                excerpt(craft.getDescription()),
                categories,
                craft.getCreatedBy().getUsername(),
                craft.getCreatedAt(),
                coverImageUrl);
    }

    // The card shows only the start of the description.
    private static String excerpt(String text) {
        return text.length() <= EXCERPT_LENGTH ? text : text.substring(0, EXCERPT_LENGTH).trim() + "…";
    }
}
